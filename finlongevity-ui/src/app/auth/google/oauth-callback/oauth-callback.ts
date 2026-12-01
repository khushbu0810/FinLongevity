import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { AuthService } from '../../../services/auth-service';

@Component({
  selector: 'app-oauth-callback',
  standalone: true,
  template: `
    <main class="oauth-callback">
      <div>
        @if (loading()) {
          <h2>Signing you in...</h2>
          <p>Please wait while we securely complete your login.</p>
        } @else {
          <h2>Google sign-in failed</h2>
          <p>{{ error() }}</p>
          <button (click)="goToLogin()">Back to sign in</button>
        }
      </div>
    </main>
  `,
  styles: [`
    .oauth-callback {
      min-height: 100vh;
      display: grid;
      place-items: center;
      text-align: center;
      font-family: Arial, sans-serif;
    }
  `]
})
export class OAuthCallback {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthService);

  readonly loading = signal(true);
  readonly error = signal('');

  constructor() {
    const code = this.route.snapshot.queryParamMap.get('code');
    const oauthError = this.route.snapshot.queryParamMap.get('error');

    if (oauthError) {
      this.fail('Google authentication was unsuccessful.');
      return;
    }

    if (!code) {
      this.fail('The Google login code is missing. Please try again.');
      return;
    }

    this.auth.exchangeGoogleCode(code).subscribe({
      next: () => {
        this.router.navigateByUrl('/dashboard');
      },
      error: err => {
        this.fail(
          err?.error?.message ||
          'Unable to complete Google sign-in. Please try again.'
        );
      }
    });
  }

  private fail(message: string): void {
    this.error.set(message);
    this.loading.set(false);
  }

  goToLogin(): void {
    this.router.navigate(['/login']);
  }
}
