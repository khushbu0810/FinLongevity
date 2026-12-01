import { ComponentFixture, TestBed } from '@angular/core/testing';
import { OAuthCallback } from './oauth-callback';

describe('OAuthCallback', () => {
  let component: OAuthCallback;
  let fixture: ComponentFixture<OAuthCallback>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [OAuthCallback],
    }).compileComponents();

    fixture = TestBed.createComponent(OAuthCallback);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
