import { TestBed } from '@angular/core/testing';
import { ChatConversationService } from './chat-conversation-service';

describe('ChatConversationService', () => {
  let service: ChatConversationService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(ChatConversationService);
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });
});
