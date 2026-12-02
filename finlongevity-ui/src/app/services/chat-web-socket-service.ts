
import { Injectable, signal } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Client, IMessage, StompSubscription } from '@stomp/stompjs';

import { environment } from '../../environments/environment';
import { AuthService } from './auth-service';

interface WebSocketTicketResponse {
    ticket: string;
    expiresInSeconds: number;
}

@Injectable({
    providedIn: 'root'
})
export class ChatWebSocketService {

    private readonly ticketUrl =
        `${environment.apiUrl}/api/customers/chat/ticket`;

    private readonly socketUrl =
        environment.apiUrl.replace(/^http/, 'ws') +
        '/api/customers/ws-chat';

    private stompClient: Client | null = null;

    readonly connected = signal(false);
    readonly connecting = signal(false);

    constructor(
        private readonly http: HttpClient,
        private readonly authService: AuthService
    ) { }


    async connect(): Promise<void> {
        if (this.connected() || this.connecting()) {
            return;
        }

        const token = this.authService.getToken();

        if (!token) {
            throw new Error('User is not authenticated.');
        }

        this.connecting.set(true);

        try {
            const response = await firstValueFrom(
                this.http.post<WebSocketTicketResponse>(
                    this.ticketUrl,
                    {},
                    {
                        headers: new HttpHeaders({
                            Authorization: `Bearer ${token}`
                        })
                    }
                )
            );

            const client = new Client({
                brokerURL:
                    `${this.socketUrl}?ticket=${encodeURIComponent(response.ticket)}`,
                connectHeaders: {},
                reconnectDelay: 0,
                heartbeatIncoming: 10000,
                heartbeatOutgoing: 10000,
                debug: (message: string) => console.log('[STOMP]', message)
            });

            this.stompClient = client;

            await new Promise<void>((resolve, reject) => {
                let settled = false;

                const fail = (error: Error) => {
                    if (!settled) {
                        settled = true;
                        reject(error);
                    }
                };

                client.onConnect = () => {
                    console.log('STOMP connected successfully.');

                    this.connected.set(true);
                    this.connecting.set(false);

                    if (!settled) {
                        settled = true;
                        resolve();
                    }
                };

                client.onStompError = (frame) => {
                    const error = new Error(
                        frame.headers['message'] || 'STOMP broker error'
                    );

                    console.error('STOMP error:', frame.body);
                    fail(error);
                };

                client.onWebSocketError = () => {
                    console.error('WebSocket error');
                    fail(new Error('WebSocket connection failed.'));
                };

                client.onWebSocketClose = () => {
                    console.log('WebSocket connection closed.');

                    this.connected.set(false);
                    this.connecting.set(false);

                    if (this.stompClient === client) {
                        this.stompClient = null;
                    }

                    fail(new Error('WebSocket connection closed before STOMP connected.'));
                };

                try {
                    client.activate();
                } catch (error) {
                    fail(
                        error instanceof Error
                            ? error
                            : new Error('Unable to activate WebSocket.')
                    );
                }
            });

        } catch (error) {
            this.connecting.set(false);
            this.connected.set(false);
            this.stompClient = null;

            console.error('Chat connection failed:', error);
            throw error;
        }
    }


    subscribe(
        destination: string,
        callback: (message: IMessage) => void
    ): StompSubscription {

        if (!this.stompClient?.connected) {
            throw new Error('STOMP connection is not established.');
        }

        return this.stompClient.subscribe(
            destination,
            callback
        );
    }

    publish(
        destination: string,
        body: unknown
    ): void {

        if (!this.stompClient?.connected) {
            throw new Error('STOMP connection is not established.');
        }

        this.stompClient.publish({
            destination,
            body: JSON.stringify(body)
        });
    }

    async disconnect(): Promise<void> {

        if (this.stompClient) {
            await this.stompClient.deactivate();
            this.stompClient = null;
        }

        this.connected.set(false);
        this.connecting.set(false);

        console.log('Chat disconnected.');
    }
}
