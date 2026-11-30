---
name: webapp-control
description: Manage the ClientFy webapp backend, Telegram bot, and Cloudflare tunnel for this workspace only. Use when the user asks /webapp-status, /webapp-start, or /webapp-stop.
category: workspace
---

# ClientFy WebApp Control (workspace-only)

This skill applies only to `/data/user/0/com.androidharness.app/files/github-projects/ClientFy-Platform-7a43d941`. Do not touch other workspaces, projects, or global processes.

## /webapp-status

1. List background jobs for this workspace: `bg_list` with `scope=workspace`.
2. Check `http://localhost:3000/api/health`.
3. If a Cloudflare tunnel is running, read its log and report the `https://...trycloudflare.com` URL.
4. Report:
   - backend running/stopped
   - bot running/stopped and username
   - mtprotoConfigured true/false
   - public URL
   - process IDs for backend/tunnel

## /webapp-start

1. Ensure dependencies are installed (`node_modules` exists); if not, run `npm install --legacy-peer-deps`.
2. If backend is not running, start it in the background:
   - `cd <workspace> && NODE_ENV=production node server.ts`
3. If a public Telegram WebApp URL is needed and no tunnel is running, start:
   - `cloudflared tunnel --url http://localhost:3000 --no-autoupdate`
4. Wait 3-5 seconds, then check `/api/health` and tunnel log.
5. If `WEBAPP_URL` in `.env` is empty or points to GitHub Pages, update it to the tunnel URL and restart backend.
6. Report the final public URL and bot status.

## /webapp-stop

1. List workspace background jobs.
2. Stop only the ClientFy backend and Cloudflare tunnel processes for this workspace using their IDs.
3. Do not kill unrelated processes.
4. Verify `localhost:3000` is no longer responding.
5. Report what was stopped.

## Safety

- Only manage processes whose command/cwd clearly belongs to this workspace.
- Never delete files, modify source code, or change git state.
- Never expose secrets from `.env`.
- If a required process is ambiguous, ask before killing it.
