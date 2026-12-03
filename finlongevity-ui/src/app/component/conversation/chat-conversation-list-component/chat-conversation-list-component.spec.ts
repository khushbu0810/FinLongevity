import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ChatConversationListComponent } from './chat-conversation-list-component';

describe('ChatConversationListComponent', () => {
  let component: ChatConversationListComponent;
  let fixture: ComponentFixture<ChatConversationListComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ChatConversationListComponent],
    }).compileComponents();

    fixture = TestBed.createComponent(ChatConversationListComponent);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
