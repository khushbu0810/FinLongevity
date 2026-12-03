
import {
  Component,
  ElementRef,
  OnDestroy,
  OnInit,
  signal,
  ViewChild
} from '@angular/core';

import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';

import { StompSubscription } from '@stomp/stompjs';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { firstValueFrom, Subscription } from 'rxjs';

import { ChatWebSocketService } from '../../../services/chat-web-socket-service';
import { AuthService } from '../../../services/auth-service';
import { environment } from '../../../../environments/environment';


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

@Component({
  selector: 'app-chat-test',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './chat-test-component.html',
  styleUrl: './chat-test-component.css'
})


export class ChatTestComponent implements OnInit, OnDestroy {

  // ==========================================
  // Component State
  // ==========================================

  conversationId = '';

  message = '';

  currentUserId = '';

  receivedMessages = signal<ChatMessageResponse[]>([]);

  receipts = signal<ChatMessageReceiptResponse[]>([]);

  historyLoading = signal(false);

  errorMessage = '';

  editingMessageId = signal<string | null>(null);
  editContent = '';

  typingUserId = signal<string | null>(null);

  private typingSubscription?: StompSubscription;
  private typingStopTimer?: ReturnType<typeof setTimeout>;
  private typingClearTimer?: ReturnType<typeof setTimeout>;

  private isTyping = false;

  private readonly apiUrl = environment.apiUrl;


  // ==========================================
  // View Reference
  // ==========================================

  @ViewChild('messagesContainer')
  private messagesContainer?: ElementRef<HTMLDivElement>;


  // ==========================================
  // Subscriptions
  // ==========================================

  private messageSubscription?: StompSubscription;

  private receiptSubscription?: StompSubscription;

  private routeSubscription?: Subscription;


  // ==========================================
  // Constructor
  // ==========================================

  constructor(
    public chat: ChatWebSocketService,
    private authService: AuthService,
    private route: ActivatedRoute,
    private http: HttpClient
  ) { }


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

        // Always initialize the conversation.
        // ChatWebSocketService.connect() safely reuses an existing connection.
        void this.connect();
      });
  }


  // ==========================================
  // Connect to WebSocket
  // ==========================================

  async connect(): Promise<void> {

    this.errorMessage = '';

    this.messageSubscription?.unsubscribe();
    this.receiptSubscription?.unsubscribe();

    this.messageSubscription = undefined;
    this.receiptSubscription = undefined;

    this.receivedMessages.set([]);

    this.receipts.set([]);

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

      // Establish WebSocket connection.
      await this.chat.connect();


      // ======================================
      // Subscribe to Messages
      // ======================================

      this.messageSubscription = this.chat.subscribe(
        `/topic/conversations/${id}`,
        response => {

          try {

            const received =
              JSON.parse(response.body) as ChatMessageResponse;

            this.addMessage(received);

            console.log('New message received:', received);


            // Acknowledge delivery only for messages
            // received from another participant.

            if (received.senderId !== this.currentUserId) {

              this.chat.publish(
                `/app/chat/messages/${received.messageId}/delivered`,
                {}
              );

              console.log(
                'Delivery acknowledgement sent:',
                received.messageId
              );

            }


            // Mark conversation messages as read.
            this.publishReadEvent(id);

          } catch (error) {

            console.error('Message processing failed:', error);

          }

        }
      );


      // ======================================
      // Subscribe to Receipts
      // ======================================

      this.receiptSubscription = this.chat.subscribe(
        `/topic/conversations/${id}/receipts`,
        response => {

          try {

            const parsed = JSON.parse(response.body) as
              ChatMessageReceiptResponse |
              ChatMessageReceiptResponse[];

            const updates = Array.isArray(parsed)
              ? parsed
              : [parsed];

            this.updateReceipts(updates);

            console.log('Receipt updates received:', updates);

          } catch (error) {

            console.error('Receipt processing failed:', error);

          }

        }
      );




      // ======================================
      // Load Previous Messages
      // ======================================

      await this.loadMessageHistory(id);

      // Mark existing unread messages as read.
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


      // Backend returns newest messages first.
      // Reverse them for chronological display.

      const chronologicalMessages = [...history].reverse();


      // Merge REST history with WebSocket messages.
      // This prevents duplicate messages.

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
  // Add Message Without Duplicates
  // ==========================================

  private addMessage(message: ChatMessageResponse): void {
    this.receivedMessages.update(existing => {
      const index = existing.findIndex(
        item => item.messageId === message.messageId
      );

      // Update an existing message (edit/delete event).
      if (index >= 0) {
        const updated = [...existing];
        updated[index] = message;
        return updated;
      }

      // Add a new message.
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

    console.log(
      'Read event sent for conversation:',
      conversationId
    );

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

    this.chat.publish(
      `/app/chat/${id}/send`,
      {
        content,
        messageType: 'TEXT'
      }
    );

    this.message = '';

  }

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

  // ==========================================
  // Disconnect
  // ==========================================

  async disconnect(): Promise<void> {

    this.messageSubscription?.unsubscribe();

    this.receiptSubscription?.unsubscribe();

    this.messageSubscription = undefined;

    this.receiptSubscription = undefined;

    await this.chat.disconnect();

  }


  // ==========================================
  // Component Cleanup
  // ==========================================

  ngOnDestroy(): void {

    this.routeSubscription?.unsubscribe();

    this.messageSubscription?.unsubscribe();

    this.receiptSubscription?.unsubscribe();

    void this.chat.disconnect();

  }

}
