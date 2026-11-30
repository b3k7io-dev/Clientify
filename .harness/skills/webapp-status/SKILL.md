---
name: webapp-status
description: Show status of the ClientFy webapp backend, Telegram bot, and Cloudflare tunnel for this workspace only. Use when the user asks /webapp-status.
category: workspace
---

# /webapp-status

Only for `/data/user/0/com.androidharness.app/files/github-projects/ClientFy-Platform-7a43d941`.

1. List workspace background jobs (`bg_list`, scope=workspace).
2. Check `http://localhost:3000/api/health`.
3. Read tunnel log and report the current `https://...trycloudflare.com` URL if running.
4. Report backend/bot/tunnel status, mtprotoConfigured, public URL, and process IDs. Do not change anything.
