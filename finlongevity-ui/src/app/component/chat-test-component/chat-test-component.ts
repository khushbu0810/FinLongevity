
import {
  Component,
  ElementRef,
  OnDestroy,
  OnInit,
  NgZone,
  signal,
  ViewChild
} from '@angular/core';

import { CommonModule, Location } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';

import { StompSubscription } from '@stomp/stompjs';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { firstValueFrom, Subscription } from 'rxjs';

import { ChatWebSocketService } from '../../services/chat-web-socket-service';
import { AuthService } from '../../services/auth-service';
import { environment } from '../../../environments/environment';
import { ChatConversationService, ChatGroupMember } from '../../services/chat-conversation-service';


interface ChatMessageResponse {
  messageId: string;
  conversationId: string;
  senderId: string;
  content: string;
  messageType: string;
  createdAt: string;
  editedAt?: string;
  deleted: boolean;
}

interface ChatMessageReceiptResponse {
  messageId: string;
  userId: string;
  deliveredAt: string | null;
  readAt: string | null;
}

interface ChatMessagePageResponse {
  content: ChatMessageResponse[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

interface ChatTypingEvent {
  userId: string;
  typing: boolean;
}

interface ChatPresenceEvent {
  userId: string;
  online: boolean;
  timestamp: string;
}

interface ChatConversationListItem {
  conversationId: string;
  conversationType: 'DIRECT' | 'GROUP';

  title: string | null;

  participantUserId: string | null;
  participantName: string | null;
  participantOnline: boolean;

  memberCount: number;
  onlineMemberCount: number;
}


@Component({
  selector: 'app-chat-test',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './chat-test-component.html',
  styleUrl: './chat-test-component.css'
})
export class ChatTestComponent implements OnInit, OnDestroy {

  conversationId = '';
  message = '';
  currentUserId = '';

  receivedMessages = signal<ChatMessageResponse[]>([]);
  receipts = signal<ChatMessageReceiptResponse[]>([]);
  historyLoading = signal(false);

  errorMessage = '';

  editingMessageId = signal<string | null>(null);
  editContent = '';

  // Typing indicator
  typingUserId = signal<string | null>(null);

  private isTyping = false;
  private typingStopTimer?: ReturnType<typeof setTimeout>;
  private typingClearTimer?: ReturnType<typeof setTimeout>;

  // Online/offline presence
  otherParticipantUserId = signal<string | null>(null);
  otherParticipantName = signal<string>('Conversation');
  otherParticipantOnline = signal(false);

  // Group conversation information
  isGroupConversation = signal(false);
  groupMemberCount = signal(0);
  groupOnlineMemberCount = signal(0);

  private readonly apiUrl = environment.apiUrl;

  @ViewChild('messagesContainer')
  private messagesContainer?: ElementRef<HTMLDivElement>;

  // WebSocket subscriptions
  private messageSubscription?: StompSubscription;
  private receiptSubscription?: StompSubscription;
  private typingSubscription?: StompSubscription;
  private presenceSubscription?: StompSubscription;
  private routeSubscription?: Subscription;

  // Group details panel
  showGroupDetails = signal(false);
  groupMembers = signal<ChatGroupMember[]>([]);
  groupDetailsLoading = signal(false);
  groupActionLoading = signal(false);
  groupError = signal('');
  groupSuccess = signal('');

  isCurrentUserAdmin = signal(false);

  // Form state
  newMemberUserIds = '';
  newGroupTitle = '';

  constructor(
    public chat: ChatWebSocketService,
    private authService: AuthService,
    private route: ActivatedRoute,
    private http: HttpClient,
    private ngZone: NgZone,
    private conversationService: ChatConversationService,
    private router: Router,
    private location: Location
  ) { }
  goBackToChats(): void {
    this.location.back();
  }

  // ==========================================
  // Component Initialization
  // ==========================================

  ngOnInit(): void {

    this.routeSubscription =
      this.route.queryParamMap.subscribe(params => {

        const id = params.get('conversationId');

        if (!id) {
          return;
        }

        this.conversationId = id;

        void this.connect();
      });
  }




  // ==========================================
  // Connect to WebSocket
  // ==========================================

  async connect(): Promise<void> {

    this.errorMessage = '';

    this.cleanupConversationSubscriptions();

    this.receivedMessages.set([]);
    this.receipts.set([]);
    this.typingUserId.set(null);

    this.otherParticipantUserId.set(null);
    this.otherParticipantName.set('Conversation');
    this.otherParticipantOnline.set(false);

    const id = this.conversationId.trim();

    if (!id) {
      this.errorMessage = 'Please provide a conversation ID.';
      return;
    }

    try {

      const currentUser = this.authService.currentUser();

      if (!currentUser) {
        throw new Error('Please log in before connecting to chat.');
      }

      this.currentUserId = String(currentUser.id);

      await this.chat.connect();

      // Load the other participant and their initial presence.
      await this.loadConversationPresence(id);

      // ======================================
      // Subscribe to Messages
      // ======================================

      this.messageSubscription = this.chat.subscribe(
        `/topic/conversations/${id}`,
        response => {

          this.ngZone.run(() => {

            try {

              const received =
                JSON.parse(response.body) as ChatMessageResponse;

              this.addMessage(received);

              if (received.senderId !== this.currentUserId) {

                this.chat.publish(
                  `/app/chat/messages/${received.messageId}/delivered`,
                  {}
                );
              }

              this.publishReadEvent(id);

            } catch (error) {
              console.error('Message processing failed:', error);
            }

          });
        }
      );


      // ======================================
      // Subscribe to Receipts
      // ======================================

      this.receiptSubscription = this.chat.subscribe(
        `/topic/conversations/${id}/receipts`,
        response => {

          this.ngZone.run(() => {

            try {

              const parsed = JSON.parse(response.body) as
                ChatMessageReceiptResponse |
                ChatMessageReceiptResponse[];

              const updates = Array.isArray(parsed)
                ? parsed
                : [parsed];

              this.updateReceipts(updates);

            } catch (error) {
              console.error('Receipt processing failed:', error);
            }

          });
        }
      );


      // ======================================
      // Subscribe to Typing Events
      // ======================================

      this.typingSubscription = this.chat.subscribe(
        `/topic/conversations/${id}/typing`,
        response => {

          this.ngZone.run(() => {

            try {

              const event =
                JSON.parse(response.body) as ChatTypingEvent;

              this.handleTypingEvent(event);

            } catch (error) {
              console.error('Typing event processing failed:', error);
            }

          });
        }
      );


      // ======================================
      // Subscribe to Presence Events
      // ======================================

      this.presenceSubscription = this.chat.subscribe(
        '/user/queue/chat/presence',
        response => {

          this.ngZone.run(() => {

            try {

              const event =
                JSON.parse(response.body) as ChatPresenceEvent;

              this.handlePresenceEvent(event);

            } catch (error) {
              console.error('Presence event processing failed:', error);
            }

          });
        }
      );


      // ======================================
      // Load Previous Messages
      // ======================================

      await this.loadMessageHistory(id);

      this.publishReadEvent(id);

      console.log('Subscribed to conversation:', id);

    } catch (error) {

      this.errorMessage =
        error instanceof Error
          ? error.message
          : 'Unable to connect to chat.';

      console.error('Chat connection error:', error);
    }
  }


  // ==========================================
  // Initial Conversation Presence
  // ==========================================

  private async loadConversationPresence(
    conversationId: string
  ): Promise<void> {

    const token = this.authService.getToken();

    if (!token) {
      return;
    }

    const headers = new HttpHeaders({
      Authorization: `Bearer ${token}`
    });

    try {

      const conversations = await firstValueFrom(
        this.http.get<ChatConversationListItem[]>(
          `${this.apiUrl}/api/customers/chat/conversations`,
          { headers }
        )
      );

      const conversation = conversations.find(
        item => item.conversationId === conversationId
      );

      if (!conversation) {
        return;
      }

      // GROUP CONVERSATION
      if (conversation.conversationType === 'GROUP') {

        this.isGroupConversation.set(true);

        this.otherParticipantName.set(
          conversation.title?.trim() || 'Group Conversation'
        );

        this.groupMemberCount.set(
          conversation.memberCount ?? 0
        );

        this.groupOnlineMemberCount.set(
          conversation.onlineMemberCount ?? 0
        );

        this.otherParticipantUserId.set(null);
        this.otherParticipantOnline.set(false);

        return;
      }

      // DIRECT CONVERSATION
      this.isGroupConversation.set(false);

      this.otherParticipantUserId.set(
        conversation.participantUserId
      );

      this.otherParticipantName.set(
        conversation.participantName?.trim() || 'Unknown User'
      );

      this.otherParticipantOnline.set(
        conversation.participantOnline
      );

    } catch (error) {

      console.error(
        'Unable to load conversation information:',
        error
      );
    }
  }


  // ==========================================
  // Handle Real-Time Presence Events
  // ==========================================

  private handlePresenceEvent(event: ChatPresenceEvent): void {
    if (this.isGroupConversation()) {
      this.groupMembers.update(members =>
        members.map(member =>
          member.userId === event.userId
            ? { ...member, online: event.online }
            : member
        )
      );

      return;
    }
    // Ignore our own presence events.
    if (event.userId === this.currentUserId) {
      return;
    }

    // Only update the participant in this direct conversation.
    if (event.userId !== this.otherParticipantUserId()) {
      return;
    }

    this.otherParticipantOnline.set(event.online);
  }


  // ==========================================
  // Load Message History
  // ==========================================

  private async loadMessageHistory(
    conversationId: string
  ): Promise<void> {

    this.historyLoading.set(true);

    try {

      const token = this.authService.getToken();

      if (!token) {
        throw new Error('Authentication token not found.');
      }

      const headers = new HttpHeaders({
        Authorization: `Bearer ${token}`
      });

      const response = await firstValueFrom(
        this.http.get<
          ChatMessagePageResponse | ChatMessageResponse[]
        >(
          `${this.apiUrl}/api/customers/chat/conversations/${conversationId}/messages?page=0&size=30`,
          { headers }
        )
      );

      const history: ChatMessageResponse[] =
        Array.isArray(response)
          ? response
          : response.content ?? [];

      const chronologicalMessages = [...history].reverse();

      for (const item of chronologicalMessages) {
        this.addMessage(item);
      }

      this.scrollToBottom();

      console.log('Message history loaded:', chronologicalMessages);

    } catch (error) {

      console.error('Failed to load message history:', error);

      this.errorMessage = 'Unable to load previous messages.';

    } finally {

      this.historyLoading.set(false);
    }
  }


  // ==========================================
  // Add / Update Message Without Duplicates
  // ==========================================

  private addMessage(message: ChatMessageResponse): void {

    this.receivedMessages.update(existing => {

      const index = existing.findIndex(
        item => item.messageId === message.messageId
      );

      if (index >= 0) {

        const updated = [...existing];

        updated[index] = message;

        return updated;
      }

      return [...existing, message].sort(
        (a, b) =>
          new Date(a.createdAt).getTime() -
          new Date(b.createdAt).getTime()
      );

    });

    this.scrollToBottom();
  }


  // ==========================================
  // Automatic Scroll
  // ==========================================

  private scrollToBottom(): void {

    requestAnimationFrame(() => {

      const element = this.messagesContainer?.nativeElement;

      if (element) {

        element.scrollTo({
          top: element.scrollHeight,
          behavior: 'smooth'
        });
      }
    });
  }


  // ==========================================
  // Update Receipts
  // ==========================================

  private updateReceipts(
    updates: ChatMessageReceiptResponse[]
  ): void {

    this.receipts.update(existing => {

      const updated = [...existing];

      for (const receipt of updates) {

        const index = updated.findIndex(
          item =>
            item.messageId === receipt.messageId &&
            item.userId === receipt.userId
        );

        if (index >= 0) {
          updated[index] = receipt;
        } else {
          updated.push(receipt);
        }
      }

      return updated;
    });
  }


  // ==========================================
  // Check Current User Message
  // ==========================================

  isMyMessage(message: ChatMessageResponse): boolean {

    return message.senderId === this.currentUserId;
  }


  // ==========================================
  // Get Message Receipt Status
  // ==========================================

  getReceiptStatus(
    message: ChatMessageResponse
  ): 'sent' | 'delivered' | 'read' {

    const receipt = this.receipts().find(
      item =>
        item.messageId === message.messageId &&
        item.userId !== this.currentUserId
    );

    if (receipt?.readAt) {
      return 'read';
    }

    if (receipt?.deliveredAt) {
      return 'delivered';
    }

    return 'sent';
  }


  // ==========================================
  // Publish Read Event
  // ==========================================

  private publishReadEvent(conversationId: string): void {

    this.chat.publish(
      `/app/chat/${conversationId}/read`,
      {}
    );
  }


  // ==========================================
  // Typing Indicator
  // ==========================================

  onMessageInput(): void {

    if (!this.chat.connected() || !this.conversationId) {
      return;
    }

    if (!this.isTyping) {

      this.isTyping = true;

      this.chat.publish(
        `/app/chat/${this.conversationId}/typing`,
        { typing: true }
      );
    }

    if (this.typingStopTimer) {
      clearTimeout(this.typingStopTimer);
    }

    this.typingStopTimer = setTimeout(() => {
      this.stopTyping();
    }, 1500);
  }


  private stopTyping(): void {

    if (this.typingStopTimer) {
      clearTimeout(this.typingStopTimer);
      this.typingStopTimer = undefined;
    }

    if (!this.isTyping) {
      return;
    }

    this.isTyping = false;

    if (this.chat.connected() && this.conversationId) {

      this.chat.publish(
        `/app/chat/${this.conversationId}/typing`,
        { typing: false }
      );
    }
  }


  private handleTypingEvent(event: ChatTypingEvent): void {

    if (event.userId === this.currentUserId) {
      return;
    }

    if (this.typingClearTimer) {
      clearTimeout(this.typingClearTimer);
      this.typingClearTimer = undefined;
    }

    if (event.typing) {

      this.typingUserId.set(event.userId);

      this.typingClearTimer = setTimeout(() => {
        this.typingUserId.set(null);
      }, 2500);

    } else {

      this.typingUserId.set(null);
    }
  }


  // ==========================================
  // Send Message
  // ==========================================

  sendMessage(): void {

    const content = this.message.trim();
    const id = this.conversationId.trim();

    if (!content || !id || !this.chat.connected()) {
      return;
    }

    this.stopTyping();

    this.chat.publish(
      `/app/chat/${id}/send`,
      {
        content,
        messageType: 'TEXT'
      }
    );

    this.message = '';
  }


  // ==========================================
  // Edit Message
  // ==========================================

  startEdit(item: ChatMessageResponse): void {

    if (!this.isMyMessage(item) || item.deleted) {
      return;
    }

    this.editingMessageId.set(item.messageId);

    this.editContent = item.content;
  }


  cancelEdit(): void {

    this.editingMessageId.set(null);

    this.editContent = '';
  }


  saveEdit(): void {

    const messageId = this.editingMessageId();
    const content = this.editContent.trim();

    if (!messageId || !content || !this.chat.connected()) {
      return;
    }

    this.chat.publish(
      `/app/chat/messages/${messageId}/edit`,
      { content }
    );

    this.cancelEdit();
  }


  // ==========================================
  // Delete Message
  // ==========================================

  deleteMessage(item: ChatMessageResponse): void {

    if (
      !this.isMyMessage(item) ||
      item.deleted ||
      !this.chat.connected()
    ) {
      return;
    }

    const confirmed = window.confirm(
      'Are you sure you want to delete this message?'
    );

    if (!confirmed) {
      return;
    }

    this.chat.publish(
      `/app/chat/messages/${item.messageId}/delete`,
      {}
    );
  }

  // Open group details panel
  async openGroupDetails(): Promise<void> {

    if (!this.isGroupConversation()) {
      return;
    }

    this.showGroupDetails.set(true);
    this.newGroupTitle = this.otherParticipantName();

    await this.loadGroupMembers();
  }


  // Close group details panel
  closeGroupDetails(): void {
    this.showGroupDetails.set(false);
    this.groupError.set('');
    this.groupSuccess.set('');
  }


  // Load group members
  async loadGroupMembers(): Promise<void> {

    this.groupDetailsLoading.set(true);
    this.groupError.set('');

    try {

      const members =
        await this.conversationService.getGroupMembers(
          this.conversationId
        );

      this.groupMembers.set(members);

      this.isCurrentUserAdmin.set(
        members.some(member =>
          member.userId === this.currentUserId &&
          member.role === 'ADMIN'
        )
      );

      this.groupMemberCount.set(members.length);
      this.groupOnlineMemberCount.set(
        members.filter(member => member.online).length
      );

    } catch (error: any) {

      console.error('Unable to load group members:', error);

      this.groupError.set(
        error?.error?.message ||
        'Unable to load group members.'
      );

    } finally {

      this.groupDetailsLoading.set(false);
    }
  }


  private getGroupActionError(error: any, fallback: string): string {
    return error?.error?.message ||
      error?.message ||
      fallback;
  }

  async addGroupMembers(): Promise<void> {

    const userIds = [...new Set(
      this.newMemberUserIds
        .split(',')
        .map(id => id.trim())
        .filter(id => id.length > 0)
    )];

    if (userIds.length === 0) {
      this.groupError.set('Enter at least one user ID.');
      return;
    }

    this.groupActionLoading.set(true);
    this.groupError.set('');
    this.groupSuccess.set('');

    try {
      await this.conversationService.addGroupMembers(
        this.conversationId,
        userIds
      );

      this.newMemberUserIds = '';
      await this.loadGroupMembers();

      this.groupSuccess.set('Members added successfully.');

    } catch (error: any) {
      this.groupError.set(
        this.getGroupActionError(error, 'Unable to add members.')
      );
    } finally {
      this.groupActionLoading.set(false);
    }
  }

  async removeGroupMember(userId: string): Promise<void> {

    if (userId === this.currentUserId) {
      this.groupError.set('Use Leave Group to leave this group.');
      return;
    }

    if (!window.confirm(`Remove user ${userId} from this group?`)) {
      return;
    }

    this.groupActionLoading.set(true);
    this.groupError.set('');
    this.groupSuccess.set('');

    try {
      await this.conversationService.removeGroupMember(
        this.conversationId,
        userId
      );

      await this.loadGroupMembers();
      this.groupSuccess.set('Member removed successfully.');

    } catch (error: any) {
      this.groupError.set(
        this.getGroupActionError(error, 'Unable to remove member.')
      );
    } finally {
      this.groupActionLoading.set(false);
    }
  }

  async promoteMember(userId: string): Promise<void> {

    this.groupActionLoading.set(true);
    this.groupError.set('');
    this.groupSuccess.set('');

    try {
      await this.conversationService.promoteMemberToAdmin(
        this.conversationId,
        userId
      );

      await this.loadGroupMembers();
      this.groupSuccess.set('Member promoted to admin.');

    } catch (error: any) {
      this.groupError.set(
        this.getGroupActionError(error, 'Unable to promote member.')
      );
    } finally {
      this.groupActionLoading.set(false);
    }
  }

  async demoteMember(userId: string): Promise<void> {

    if (!window.confirm(`Remove admin privileges from ${userId}?`)) {
      return;
    }

    this.groupActionLoading.set(true);
    this.groupError.set('');
    this.groupSuccess.set('');

    try {
      await this.conversationService.demoteAdminToMember(
        this.conversationId,
        userId
      );

      await this.loadGroupMembers();
      this.groupSuccess.set('Admin privileges removed.');

    } catch (error: any) {
      this.groupError.set(
        this.getGroupActionError(error, 'Unable to demote admin.')
      );
    } finally {
      this.groupActionLoading.set(false);
    }
  }

  async renameGroup(): Promise<void> {

    const title = this.newGroupTitle.trim();

    if (!title) {
      this.groupError.set('Group name cannot be empty.');
      return;
    }

    if (title.length > 100) {
      this.groupError.set('Group name cannot exceed 100 characters.');
      return;
    }

    this.groupActionLoading.set(true);
    this.groupError.set('');
    this.groupSuccess.set('');

    try {
      await this.conversationService.renameGroup(
        this.conversationId,
        title
      );

      this.otherParticipantName.set(title);
      this.groupSuccess.set('Group name updated successfully.');

    } catch (error: any) {
      this.groupError.set(
        this.getGroupActionError(error, 'Unable to rename group.')
      );
    } finally {
      this.groupActionLoading.set(false);
    }
  }

  async leaveGroup(): Promise<void> {

    if (!window.confirm('Are you sure you want to leave this group?')) {
      return;
    }

    this.groupActionLoading.set(true);
    this.groupError.set('');

    try {
      await this.conversationService.leaveGroup(this.conversationId);

      this.closeGroupDetails();

      await this.chat.disconnect();

      await this.router.navigate(['/chat']);

    } catch (error: any) {
      this.groupError.set(
        this.getGroupActionError(error, 'Unable to leave group.')
      );
    } finally {
      this.groupActionLoading.set(false);
    }
  }

  // ==========================================
  // Cleanup Conversation Subscriptions
  // ==========================================

  private cleanupConversationSubscriptions(): void {

    this.messageSubscription?.unsubscribe();
    this.receiptSubscription?.unsubscribe();
    this.typingSubscription?.unsubscribe();
    this.presenceSubscription?.unsubscribe();

    this.messageSubscription = undefined;
    this.receiptSubscription = undefined;
    this.typingSubscription = undefined;
    this.presenceSubscription = undefined;

    this.isGroupConversation.set(false);
    this.groupMemberCount.set(0);
    this.groupOnlineMemberCount.set(0);

    this.showGroupDetails.set(false);
    this.groupMembers.set([]);
    this.isCurrentUserAdmin.set(false);
    this.groupError.set('');
    this.groupSuccess.set('');

    if (this.typingStopTimer) {
      clearTimeout(this.typingStopTimer);
      this.typingStopTimer = undefined;
    }

    if (this.typingClearTimer) {
      clearTimeout(this.typingClearTimer);
      this.typingClearTimer = undefined;
    }

    this.isTyping = false;
    this.typingUserId.set(null);
  }


  // ==========================================
  // Disconnect
  // ==========================================

  async disconnect(): Promise<void> {

    this.stopTyping();

    this.cleanupConversationSubscriptions();

    await this.chat.disconnect();
  }


  // ==========================================
  // Component Cleanup
  // ==========================================

  ngOnDestroy(): void {

    this.routeSubscription?.unsubscribe();

    this.stopTyping();

    this.cleanupConversationSubscriptions();

    void this.chat.disconnect();
  }

}
