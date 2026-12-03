import { Injectable } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

import { environment } from '../../environments/environment';
import { AuthService } from './auth-service';

export interface ChatConversation {
    conversationId: string;
    conversationType: 'DIRECT' | 'GROUP';
    title: string | null;
    participantUserId: string | null;
    participantName: string | null;
    participantOnline: boolean;
    createdAt: string;
    lastMessageAt: string | null;
    lastMessagePreview: string | null;
    unreadCount: number;
    // Group information
    memberCount: number;
    onlineMemberCount: number;
}

export interface CreateDirectConversationRequest {
    recipientUserId: string;
}

export interface CreateDirectConversationResponse {
    conversationId: string;
    conversationType: 'DIRECT' | 'GROUP';
}

export interface CreateGroupConversationRequest {
    title: string;
    memberUserIds: string[];
}

@Injectable({
    providedIn: 'root'
})
export class ChatConversationService {

    private readonly conversationsUrl =
        `${environment.apiUrl}/api/customers/chat/conversations`;

    constructor(
        private readonly http: HttpClient,
        private readonly authService: AuthService
    ) { }

    private getHeaders(): HttpHeaders {
        const token = this.authService.getToken();

        if (!token) {
            throw new Error('User is not authenticated.');
        }

        return new HttpHeaders({
            Authorization: `Bearer ${token}`
        });
    }

    async getMyConversations(): Promise<ChatConversation[]> {
        return await firstValueFrom(
            this.http.get<ChatConversation[]>(
                this.conversationsUrl,
                { headers: this.getHeaders() }
            )
        );
    }

    async createDirectConversation(
        recipientUserId: string
    ): Promise<CreateDirectConversationResponse> {

        return await firstValueFrom(
            this.http.post<CreateDirectConversationResponse>(
                `${this.conversationsUrl}/direct`,
                { recipientUserId },
                { headers: this.getHeaders() }
            )
        );
    }

    async createGroupConversation(
        title: string,
        memberUserIds: string[]
    ): Promise<CreateDirectConversationResponse> {

        const request: CreateGroupConversationRequest = {
            title,
            memberUserIds
        };

        return await firstValueFrom(
            this.http.post<CreateDirectConversationResponse>(
                `${this.conversationsUrl}/group`,
                request,
                { headers: this.getHeaders() }
            )
        );
    }
}