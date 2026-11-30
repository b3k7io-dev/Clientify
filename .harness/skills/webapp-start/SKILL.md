---
name: webapp-start
description: Start the ClientFy webapp backend, Telegram bot, and Cloudflare tunnel for this workspace only. Use when the user asks /webapp-start.
category: workspace
---

# /webapp-start

Only for `/data/user/0/com.androidharness.app/files/github-projects/ClientFy-Platform-7a43d941`.

1. Ensure dependencies are installed; if not, run `npm install --legacy-peer-deps`.
2. If backend is not running, start it in the background:
   `cd <workspace> && NODE_ENV=production node server.ts`
3. If no tunnel is running, start:
   `cloudflared tunnel --url http://localhost:3000 --no-autoupdate`
4. Wait 3-5 seconds, check `/api/health` and tunnel log.
5. If `WEBAPP_URL` in `.env` is empty or points to GitHub Pages, set it to the tunnel URL and restart backend.
6. Report final public URL and bot status. Do not modify source code or git state.
