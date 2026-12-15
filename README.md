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

## Deploy to Render (free testing setup)

The repository includes a `Dockerfile` and `render.yaml`. The Blueprint file
describes the web service and PostgreSQL database so Render can create both
together.

1. Push the repository to GitHub.
2. Sign in at [Render](https://dashboard.render.com), choose **New → Blueprint**,
   and connect `chimmy003/connectHUB`.
3. Select the `main` branch and confirm `render.yaml`.
4. When Render asks for values, enter:
   - `APP_ADMIN_EMAIL`: your email address; register with it to get the admin role.
   - `SPRING_MAIL_USERNAME`: the Gmail account that sends verification emails.
   - `SPRING_MAIL_PASSWORD`: that account's Google App Password. Treat it as a
     secret; enter it only in Render.
5. Start the deploy. Render builds the Docker image, creates PostgreSQL, and
   supplies the database connection details. The app uses Render's public URL
   automatically when building verification links.
6. Open the `connecthub` web service URL shown in Render. Register using
   `APP_ADMIN_EMAIL`, open the verification email, then invite testers.

The current Blueprint uses Render's Free plans for testing. Free web services
can sleep after inactivity and take about a minute to wake up. The free
PostgreSQL database expires after 30 days. Free web services also have an
ephemeral filesystem: uploaded documents and profile pictures can disappear
when the service restarts or sleeps. Keep only disposable test data there;
for persistent uploads, use a paid web service with a persistent disk or move
media storage to a durable object-storage service.

## Message notifications

Open **Account details → Message notifications** to allow browser notifications
and enable or disable the message sound. Browser notifications require
permission and HTTPS (or localhost). When the page is in the background,
messages can trigger a system notification while the app remains open and
connected; messages in another conversation show an in-app popup when the app
is focused. This is not Web Push, so notifications are not delivered after the
app/browser is closed.