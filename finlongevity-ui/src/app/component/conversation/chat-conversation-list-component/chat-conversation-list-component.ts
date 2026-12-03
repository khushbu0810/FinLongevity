
import {
  Component,
  computed,
  NgZone,
  OnDestroy,
  OnInit,
  signal
} from '@angular/core';

import { Router } from '@angular/router';
import { CommonModule, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';

import {
  ChatConversation,
  ChatConversationService
} from '../../../services/chat-conversation-service';

import { ChatWebSocketService } from '../../../services/chat-web-socket-service';
import { StompSubscription } from '@stomp/stompjs';

interface ChatInboxEvent {
  conversationId: string;
  messageId: string;
  recipientUserId: string;
  senderId: string;
  content: string;
  messageType: string;
  createdAt: string;
  unreadCount: number;
}

interface ChatPresenceEvent {
  userId: string;
  online: boolean;
  timestamp: string;
}

@Component({
  standalone: true,
  imports: [CommonModule, DatePipe, FormsModule],
  selector: 'app-chat-conversation-list-component',
  styleUrl: './chat-conversation-list-component.css',
  templateUrl: './chat-conversation-list-component.html',
})
export class ChatConversationListComponent implements OnInit, OnDestroy {

  conversations = signal<ChatConversation[]>([]);
  loading = signal(false);
  errorMessage = signal('');

  showNewChat = signal(false);
  recipientUserId = signal('');
  creatingConversation = signal(false);
  createError = signal('');

  searchQuery = signal('');

  showNewGroup = signal(false);
  groupTitle = signal('');
  groupMemberUserIds = signal('');
  creatingGroup = signal(false);
  groupCreateError = signal('');

  private inboxSubscription: StompSubscription | null = null;
  private presenceSubscription: StompSubscription | null = null;

  constructor(
    private readonly conversationService: ChatConversationService,
    private readonly chatWebSocketService: ChatWebSocketService,
    private readonly router: Router,
    private readonly ngZone: NgZone
  ) { }

  ngOnInit(): void {
    this.initializeInbox();
  }

  // Open group creation modal.
  openNewGroup(): void {
    this.groupTitle.set('');
    this.groupMemberUserIds.set('');
    this.groupCreateError.set('');
    this.showNewGroup.set(true);
  }

  // Close group creation modal.
  closeNewGroup(): void {
    if (this.creatingGroup()) {
      return;
    }

    this.showNewGroup.set(false);
    this.groupCreateError.set('');
  }

  // Create a group conversation.
  async createGroup(): Promise<void> {

    const title = this.groupTitle().trim();

    const memberUserIds = [
      ...new Set(
        this.groupMemberUserIds()
          .split(',')
          .map(id => id.trim())
          .filter(id => id.length > 0)
      )
    ];

    if (!title) {
      this.groupCreateError.set('Please enter a group name.');
      return;
    }

    if (memberUserIds.length === 0) {
      this.groupCreateError.set('Please enter at least one other member ID.');
      return;
    }

    this.creatingGroup.set(true);
    this.groupCreateError.set('');

    try {

      const response =
        await this.conversationService.createGroupConversation(
          title,
          memberUserIds
        );

      this.showNewGroup.set(false);

      await this.loadConversations();

      await this.router.navigate(['/chat-test'], {
        queryParams: {
          conversationId: response.conversationId
        }
      });

    } catch (error: any) {

      console.error('Unable to create group:', error);

      this.groupCreateError.set(
        error?.error?.message ||
        error?.error?.detail ||
        'Unable to create group. Please verify the member IDs.'
      );

    } finally {

      this.creatingGroup.set(false);
    }
  }

  // Initialize REST data and shared WebSocket subscriptions.
  private async initializeInbox(): Promise<void> {

    await this.loadConversations();

    try {

      // Reuse the existing WebSocket connection.
      await this.chatWebSocketService.connect();

      // Inbox messages subscription.
      this.inboxSubscription =
        this.chatWebSocketService.subscribe(
          '/user/queue/chat/inbox',
          message => {

            try {
              const event: ChatInboxEvent =
                JSON.parse(message.body);

              this.ngZone.run(() => {
                this.handleInboxEvent(event);
              });

            } catch (error) {
              console.error('Invalid inbox event:', error);
            }
          }
        );

      // Online/offline presence subscription.
      this.presenceSubscription =
        this.chatWebSocketService.subscribe(
          '/user/queue/chat/presence',
          message => {

            try {
              const event: ChatPresenceEvent =
                JSON.parse(message.body);

              this.ngZone.run(() => {
                this.handlePresenceEvent(event);
              });

            } catch (error) {
              console.error('Invalid presence event:', error);
            }
          }
        );

      console.log('Real-time inbox subscription active.');
      console.log('Real-time presence subscription active.');

    } catch (error) {

      console.error(
        'Unable to connect to real-time inbox:',
        error
      );

      // REST conversation list remains available.
    }
  }

  // Handle incoming messages and update conversation preview.
  private handleInboxEvent(event: ChatInboxEvent): void {

    this.conversations.update(currentConversations => {

      const updatedConversations = currentConversations.map(
        conversation => {

          if (conversation.conversationId !== event.conversationId) {
            return conversation;
          }

          return {
            ...conversation,
            lastMessagePreview: event.content,
            lastMessageAt: event.createdAt,
            unreadCount: event.unreadCount
          };
        }
      );

      // Move recently updated conversation to the top.
      return updatedConversations.sort((a, b) => {

        const dateA = a.lastMessageAt
          ? new Date(a.lastMessageAt).getTime()
          : 0;

        const dateB = b.lastMessageAt
          ? new Date(b.lastMessageAt).getTime()
          : 0;

        return dateB - dateA;
      });
    });
  }

  // Handle online/offline status changes.
  private handlePresenceEvent(event: ChatPresenceEvent): void {

    this.conversations.update(currentConversations => {

      return currentConversations.map(conversation => {

        if (conversation.participantUserId !== event.userId) {
          return conversation;
        }

        return {
          ...conversation,
          participantOnline: event.online
        };
      });
    });
  }

  // Unsubscribe without disconnecting the shared WebSocket.
  ngOnDestroy(): void {

    this.inboxSubscription?.unsubscribe();
    this.inboxSubscription = null;

    this.presenceSubscription?.unsubscribe();
    this.presenceSubscription = null;
  }

  // Search conversations.
  filteredConversations = computed(() => {

    const query = this.searchQuery().trim().toLowerCase();

    if (!query) {
      return this.conversations();
    }

    return this.conversations().filter(conversation => {

      const name =
        this.getConversationName(conversation).toLowerCase();

      const preview =
        (conversation.lastMessagePreview || '').toLowerCase();

      const title =
        (conversation.title || '').toLowerCase();

      return (
        name.includes(query) ||
        preview.includes(query) ||
        title.includes(query)
      );
    });
  });

  // Load conversations from REST API.
  async loadConversations(): Promise<void> {

    this.loading.set(true);
    this.errorMessage.set('');

    try {

      const response =
        await this.conversationService.getMyConversations();

      this.conversations.set(response);

    } catch (error) {

      console.error('Unable to load conversations:', error);

      this.errorMessage.set(
        'Unable to load conversations. Please try again.'
      );

    } finally {

      this.loading.set(false);
    }
  }

  // Open new chat modal.
  openNewChat(): void {

    this.recipientUserId.set('');
    this.createError.set('');
    this.showNewChat.set(true);
  }

  closeNewChat(): void {

    if (this.creatingConversation()) {
      return;
    }

    this.showNewChat.set(false);
    this.createError.set('');
  }

  // Create a direct conversation.
  async startConversation(): Promise<void> {

    const userId = this.recipientUserId().trim();

    if (!userId) {
      this.createError.set('Please enter the recipient user ID.');
      return;
    }

    this.creatingConversation.set(true);
    this.createError.set('');

    try {

      const response =
        await this.conversationService.createDirectConversation(userId);

      this.showNewChat.set(false);

      await this.router.navigate(['/chat-test'], {
        queryParams: {
          conversationId: response.conversationId
        }
      });

    } catch (error: any) {

      console.error('Unable to create conversation:', error);

      this.createError.set(
        error?.error?.message ||
        error?.error?.detail ||
        'Unable to start conversation. Check the user ID and try again.'
      );

    } finally {

      this.creatingConversation.set(false);
    }
  }

  // Open an existing conversation.
  openConversation(conversation: ChatConversation): void {

    this.router.navigate(['/chat-test'], {
      queryParams: {
        conversationId: conversation.conversationId
      }
    });
  }

  // Get conversation display name.
  getConversationName(conversation: ChatConversation): string {

    if (conversation.title?.trim()) {
      return conversation.title;
    }

    if (conversation.conversationType === 'DIRECT') {

      return conversation.participantName?.trim()
        || 'Unknown User';
    }

    return 'Group Conversation';
  }

  // Get avatar initial.
  getConversationInitial(conversation: ChatConversation): string {

    return this.getConversationName(conversation)
      .charAt(0)
      .toUpperCase();
  }

  // Get last message preview.
  getMessagePreview(conversation: ChatConversation): string {

    return conversation.lastMessagePreview?.trim()
      || 'No messages yet. Start a conversation!';
  }

  trackByConversation(
    index: number,
    conversation: ChatConversation
  ): string {

    return conversation.conversationId;
  }
}
