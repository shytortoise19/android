# ZenFlow local desk

Use one PC and one Android phone. Both work offline. The phone initiates a **manual two-way sync** for books, daily goals and major to-dos. Time blocks, habits, journal entries, focus history and other app data stay on Android. Sync is separate from encrypted Android backups.

## Start on Windows

1. Install Python 3.11 or newer. Unzip the desktop package into a private directory outside OneDrive. Open PowerShell there.
2. Run these commands once. Installing cryptography requires an internet connection unless already available locally.

```powershell
py -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
ipconfig
```

3. Find the Wi-Fi adapter's IPv4 address. Replace the example address below with yours. Run this command whenever you want to use the PC app.

```powershell
.\.venv\Scripts\python.exe server.py 192.168.1.25
```

On Linux or macOS use `python3 -m venv .venv`, `.venv/bin/python -m pip install -r requirements.txt` and `.venv/bin/python server.py 192.168.1.25`.

4. Choose a unique password of at least 12 characters. Keep it safe. The PC vault cannot recover a lost password. A browser opens on this PC. Keep the terminal open. Press Ctrl+C to stop the server.
5. Allow inbound TCP 8743 only on your trusted private LAN. Never forward the port through a router. Desktop access uses loopback port 8742 and a private link. Do not share that link.

## Pair and sync

- First make an encrypted backup on Android. Transfer the generated **pair.json** from the path printed by the PC to your phone via USB. Keep this file secret. Anyone with it and network access can read and modify shared records.
- Open Android Settings → Local PC → Load pairing file. Select pair.json, then remove both loose copies. Tap **Sync now**. On the PC click **Refresh from PC**. Both devices need to be on the same local network for sync. No background connection is required.
- After editing on either device, sync on the phone and refresh on the PC. Delete records on the phone. Existing phone task metadata is retained. Limit each exchange to 8 MiB. Before switching phones or restoring a backup, save independent copies of both datasets. Deletions and restores propagate on sync.
- If both devices edit an item, the server stops that sync. Refresh the PC, copy any PC text you want to keep, select **Use phone**, then sync again and reapply the desired changes.
- If the address changes, the one-year certificate expires, or a pairing secret is lost, restart with `--pair` after the address to rotate credentials. Forget PC on the phone and load the new file. Forget PC alone does not revoke stolen credentials.
- The encrypted PC records and server credentials are in `.zenflow-desk` under your user home. Back up this whole folder with the server stopped. Keep the password separately. Close the browser tab after use.

## Reading and the 90-day plan

Android Study → Books stores your own titles, progress and notes. The shelf is independent of topic resource links. Use Study → 90 Days → Load offline plan with the separately supplied Mastery.json. The phone saves an encrypted local copy. Keep the original file for reimport. Open Notion goes to the original page and requires network access and the right Notion account.

On the PC select 90 Days and choose Mastery.json in your browser. It stays in that tab and is never sent to the server. The static reading copy does not update or write to Notion.

## Developer checks

Run `python -m unittest -v` in this folder. Test with disposable data before trusting a device upgrade. Confirm a book edited on both devices triggers a conflict, a wrong pairing file fails, and a PC edit reaches the phone after Sync now.
