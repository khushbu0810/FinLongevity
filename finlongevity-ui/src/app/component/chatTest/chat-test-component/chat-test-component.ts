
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


@Component({
  selector: 'app-chat-test',
  standalone: true,
  imports: [CommonModule, FormsModule],

  template: `
    <div class="chat-page">

      <div class="chat-window">

        <!-- Header -->
        <header class="chat-header">

          <div class="header-user">

            <div class="user-avatar">FL</div>

            <div>
              <h2>FinLongevity Chat</h2>

              <span class="connection-status">
                <span
                  class="status-dot"
                  [class.online]="chat.connected()">
                </span>

                {{ chat.connected() ? 'Connected' : 'Disconnected' }}
              </span>
            </div>

          </div>

          <button
            class="disconnect-btn"
            (click)="disconnect()"
            [disabled]="!chat.connected()">
            Disconnect
          </button>

        </header>


        <!-- Conversation ID -->
        <div class="conversation-info">

          <input
            [(ngModel)]="conversationId"
            placeholder="Conversation UUID"
            [disabled]="chat.connected()">

          <button
            (click)="connect()"
            [disabled]="chat.connected() || chat.connecting() || !conversationId.trim()">

            {{ chat.connecting() ? 'Connecting...' : 'Connect' }}

          </button>

        </div>


        <!-- Messages -->
        <main class="messages-area" #messagesContainer>

          <div class="history-loader" *ngIf="historyLoading()">
            Loading conversation...
          </div>

          <div
            class="empty-state"
            *ngIf="!historyLoading() && receivedMessages().length === 0">

            <div class="empty-icon">💬</div>

            <h3>Start a conversation</h3>

            <p>Your messages will appear here.</p>

          </div>


          <div
            *ngFor="let item of receivedMessages()"
            class="message-row"
            [class.my-message-row]="isMyMessage(item)">

            <div
              class="message-bubble"
              [class.my-message]="isMyMessage(item)"
              [class.other-message]="!isMyMessage(item)">

              <span
                class="sender-label"
                *ngIf="!isMyMessage(item)">

                {{ item.senderId }}

              </span>

              <p>{{ item.content }}</p>

              <div class="message-meta">

                <span>
                  {{ item.createdAt | date:'shortTime' }}
                </span>

                <span
                  *ngIf="isMyMessage(item)"
                  class="receipt-status"
                  [class.read]="getReceiptStatus(item) === 'read'">

                  <ng-container [ngSwitch]="getReceiptStatus(item)">

                    <span *ngSwitchCase="'sent'">✓</span>

                    <span *ngSwitchCase="'delivered'">✓✓</span>

                    <span *ngSwitchCase="'read'">✓✓</span>

                  </ng-container>

                </span>

              </div>

            </div>

          </div>

        </main>


        <!-- Message Input -->
        <footer class="chat-input-area">

          <input
            [(ngModel)]="message"
            placeholder="Write a message..."
            [disabled]="!chat.connected()"
            (keyup.enter)="sendMessage()">

          <button
            class="send-btn"
            (click)="sendMessage()"
            [disabled]="!chat.connected() || !message.trim()">

            Send ➤

          </button>

        </footer>


        <!-- Error -->
        <p *ngIf="errorMessage" class="error-message">
          {{ errorMessage }}
        </p>

      </div>

    </div>
  `,

  styleUrls: ['./chat-test-component.css']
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

        if (!this.chat.connected() && !this.chat.connecting()) {
          void this.connect();
        }

      });

  }


  // ==========================================
  // Connect to WebSocket
  // ==========================================

  async connect(): Promise<void> {

    this.errorMessage = '';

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

      if (existing.some(item => item.messageId === message.messageId)) {
        return existing;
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
