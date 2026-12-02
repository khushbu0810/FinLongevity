import { Component, OnInit, signal } from '@angular/core';
import { Router } from '@angular/router';
import { CommonModule, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';

import {
  ChatConversation,
  ChatConversationService
} from '../../../services/chat-conversation-service';

@Component({
  standalone: true,
  imports: [CommonModule, DatePipe, FormsModule],
  selector: 'app-chat-conversation-list-component',
  styleUrl: './chat-conversation-list-component.css',
  templateUrl: './chat-conversation-list-component.html',
})
export class ChatConversationListComponent implements OnInit {

  conversations = signal<ChatConversation[]>([]);
  loading = signal(false);
  errorMessage = signal('');

  showNewChat = signal(false);
  recipientUserId = signal('');
  creatingConversation = signal(false);
  createError = signal('');

  constructor(
    private readonly conversationService: ChatConversationService,
    private readonly router: Router
  ) { }

  ngOnInit(): void {
    this.loadConversations();
  }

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

      // Navigate to the existing chat component.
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

  openConversation(conversation: ChatConversation): void {
    this.router.navigate(['/chat-test'], {
      queryParams: {
        conversationId: conversation.conversationId
      }
    });
  }

  getConversationName(conversation: ChatConversation): string {
    if (conversation.title?.trim()) {
      return conversation.title;
    }

    return conversation.conversationType === 'DIRECT'
      ? 'Direct Conversation'
      : 'Group Conversation';
  }

  trackByConversation(
    index: number,
    conversation: ChatConversation
  ): string {
    return conversation.conversationId;
  }
}