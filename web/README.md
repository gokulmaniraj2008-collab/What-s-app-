# Relay Desk Web

Responsive Next.js web workspace for Relay Desk. The existing Android app remains untouched.

## Run locally

```bash
cd web
npm install
npm run dev
```

## Deploy to Vercel

1. Import this GitHub repository into Vercel.
2. Set **Root Directory** to `web`.
3. Framework preset: **Next.js**.
4. Deploy.

The current web app is a frontend preview. It does not send real WhatsApp messages or persist data yet. Before enabling production integrations, configure Firebase Authentication/Firestore and server-side API routes. Store secrets only in Vercel Environment Variables; never expose Meta access tokens or Gemini API keys in browser code.

Suggested server-side environment variables (not required to render the preview):

- `GEMINI_API_KEY`
- Firebase web configuration values: `NEXT_PUBLIC_FIREBASE_API_KEY`, `NEXT_PUBLIC_FIREBASE_AUTH_DOMAIN`, `NEXT_PUBLIC_FIREBASE_PROJECT_ID`, `NEXT_PUBLIC_FIREBASE_APP_ID`
- WhatsApp credentials should remain server-only: `WHATSAPP_ACCESS_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID`, `WHATSAPP_VERIFY_TOKEN`
