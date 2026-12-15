# connectHUB

## Email verification (Gmail SMTP)

New accounts receive a verification link by email. For Gmail, use a Google
**App Password** (not your normal Google password); the Google account must have
2-Step Verification enabled. Keep the App Password out of source control.

Set these environment variables before starting the application:

```text
SPRING_MAIL_USERNAME=your-sender@gmail.com
SPRING_MAIL_PASSWORD=your-16-character-app-password
MAIL_FROM=your-sender@gmail.com
APP_BASE_URL=http://localhost:8080
```

The app defaults to Gmail SMTP on port 587 with STARTTLS. `MAIL_FROM` should be
the same Gmail address as `SPRING_MAIL_USERNAME`, otherwise Gmail may reject
the sender. SMTP settings can be overridden with `SPRING_MAIL_HOST` and
`SPRING_MAIL_PORT`.

For local development, set the variables in the terminal before launching:

```powershell
$env:SPRING_MAIL_USERNAME = "your-sender@gmail.com"
$env:SPRING_MAIL_PASSWORD = "your-16-character-app-password"
$env:MAIL_FROM = $env:SPRING_MAIL_USERNAME
$env:APP_BASE_URL = "http://localhost:8080"
.\mvnw.cmd spring-boot:run
```

To let other people verify their accounts, deploy the app to a public HTTPS
address and set `APP_BASE_URL` to that exact address (for example,
`https://your-app.example.com`). `localhost` only works on the computer running
the app. Store the SMTP credentials as private environment variables in the
hosting provider; do not commit them to this repository. Users verify
themselves by opening the email link, so the app does not require the owner to
approve accounts manually.

If registration was attempted before SMTP was configured, the account may
already exist as unverified. After configuring SMTP, sign in with that email
and use **Resend verification email** instead of registering again.