# Private account names (not in the repository)

The native app names and marks account chips ("Axis Savings", closed cards) from a table of the user's own accounts. That table is
private data, so it is **not** in the code. The app reads it at start-up from `assets/known-accounts.json`, a file git ignores
(`.gitignore`). Without the file the table is empty and chips show the plain text parsed from each message (e.g. "Axis ••1234").

File format: `[{"key":"axis:account:1234","name":"My Axis Savings","closed":false}]` (`key` = `issuer:kind:last digits`, as in
as in the old web app).

## On your own machine
Write the file by hand in the format above, then build as usual. (The old web app's table is still in git history, tag `V2.2`.)

## In CI, after the repository is private (to do together)
1. Make the repository private, then write the file as above and base64 it: `base64 -w0 native/app/src/main/assets/known-accounts.json`.
2. GitHub > Settings > Secrets and variables > Actions > New secret `PING_KNOWN_ACCOUNTS_BASE64` = that text.
3. In `.github/workflows/native-build.yml`, before the "Build signed release APKs" step, add:
   ```yaml
   - name: Private account names (secret, optional)
     env:
       PING_KNOWN_ACCOUNTS_BASE64: ${{ secrets.PING_KNOWN_ACCOUNTS_BASE64 }}
     run: |
       if [ -n "$PING_KNOWN_ACCOUNTS_BASE64" ]; then
         echo "$PING_KNOWN_ACCOUNTS_BASE64" | base64 -d > app/src/main/assets/known-accounts.json
       else
         echo "No private account table: chips use the plain parsed text."
       fi
   ```
   (the step's working directory is `native/`). Do the same in any other workflow that builds an APK you install.
4. Never print the file in a log, and keep the unit-test job free of it (tests use a synthetic table).

## Until then
CI builds have NO account names; builds you compile yourself with the file in place do. This only affects the names on chips, nothing else.

## What already leaked
`KnownAccountsData.kt` (Phase 3a to Phase 5) and the old app's `src/utils/instrument.ts` on `main` were public. Removing the file from new
commits does not remove it from git history, forks or caches.
