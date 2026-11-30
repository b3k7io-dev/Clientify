---
name: webapp-stop
description: Stop the ClientFy webapp backend and Cloudflare tunnel for this workspace only. Use when the user asks /webapp-stop.
category: workspace
---

# /webapp-stop

Only for `/data/user/0/com.androidharness.app/files/github-projects/ClientFy-Platform-7a43d941`.

1. List workspace background jobs.
2. Stop only this workspace's backend and tunnel processes by their IDs.
3. Do not kill unrelated processes.
4. Verify `localhost:3000` no longer responds.
5. Report what was stopped. Do not delete files or modify source code.
