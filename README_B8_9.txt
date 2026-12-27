GRAHA ADMIN B8.9 — RESTORE ORIGINAL UI + LIVE BACKEND (UAT)
========================================================

BASELINE
Source Graha Asoka v3.2.3 + B8 Live Operations + B8.8, compared with graha_admin.zip.
No changes to Graha Shop. Keep the integration-v3.2.3 branch, existing accounts, secrets, and data.
B8.9 is a candidate for user acceptance testing, not a certified production APK.

INSTALL IN THIS ORDER (WINDOWS)
1. Keep current B8.8 commit on GitHub as a rollback checkpoint. Do not delete database data.
2. Extract this ZIP. It contains graha_admin/, .github/, B8_9_ADMIN_RPC.sql and this README.
3. Before copying files, open B8_9_ADMIN_RPC.sql and copy ALL of it to a NEW Supabase SQL Editor query.
   Name: B8.9 - Original Admin Live Repository. Run once. All migration statements are in a transaction.
   Last result should be one row: B8.9, four true columns (admin_read_enabled, admin_rpc_enabled,
   anon_read_blocked, anon_rpc_blocked). If ERROR, stop and send the error; do not drop or reset tables.
   Migration adds only new admin RPCs, manual receipt classification, correction ledger, scoped storage
   permissions and a public hero bucket; appends corrections to the existing financial view.
   Existing guest, booking, session, payment and B8 order RPCs are not replaced.
   Take a database backup before production migration if available. Test data only for UAT.
4. Copy contents of extracted ZIP (not its enclosing folder) into:
   C:\Users\IDEAPAD 330\Documents\GitHub\graha_asoka
   Choose Replace files in destination. Avoid nested graha_admin/graha_admin.
5. In GitHub Desktop, branch integration-v3.2.3, check changed files. Commit summary:
   B8.9 - Restore Original Admin UI and Live Repository
   Push origin. Do not add .env, keystore, admin password or secret/service_role key.
6. Open https://github.com/wong682/graha_asoka/actions/workflows/build-graha-admin.yml
   Run workflow -> integration-v3.2.3. Verify run is for the B8.9 commit.
   Artifact expected: Graha-Admin-v3.2.3-B8.9-APK
   APK expected: Graha-Admin-v3.2.3-B8.9-debug.apk
   On red build, send exact Kotlin/Gradle error; do not revert to console or run random SQL.
7. Install NEW APK on phone. App version 3.2.3-b8.9, versionCode 9.
   GitHub debug signing can differ each run; if update is rejected, uninstall the old debug APK
   (clears local app data only), then install new APK. Do not erase Supabase data.
8. Expected login: original AdminSignInScreen; light background, provider description B8.9.
   After login: original Home, Booking, Order, Nota, Lainnya navigation. No temporary Live console.
   If old console is visible, wrong artifact was installed; do not modify SQL.

UAT SEQUENCE
A. Login using existing Supabase admin account. Incorrect password must fail. No mock credentials.
B. Confirm original layout, clear text, six courts, order empty state. Booking 02:00 UTC should show 09:00 WIB.
C. Start Graha Shop with PowerShell:
   cd "C:\Users\IDEAPAD 330\Documents\GitHub\graha_asoka\graha_shop"
   npm run dev
   Open http://localhost:3000. Use a new future test booking; approve in Admin, refresh customer history.
D. Add and release a maintenance block for free court/date. Latest v3.2.3 design is full-day inclusive
   date range, matching the actual court_blocks schema and reservation trigger, not old five-hour chips.
   Walk-in duration permits contiguous available hours (no artificial six-hour cap).
E. Create a test product with actual photo, price and availability; ensure metadata sync to Shop.
   Existing B7 Shop product adapter returns empty image_url; Android cannot fix that without a web patch.
F. At a valid scheduled time start a test session, create product order in Shop, process and complete
   in Admin, confirm actual payment only when received. End session and confirm booking payment.
   Avoid contaminating actual financial records; use staging or approved test protocol.
G. Verify receipt, manual receipt, expense, corrections, report/PDF, settings, content and photo upload.
H. Test access without admin JWT, double booking, order race, cancellation and duplicate payment in staging.

OTP CONFIGURATION (NO FIXED CODE)
Password recovery now uses Supabase Auth /recover, /verify(type=recovery), and /user password update.
For 6-digit code email, configure Reset Password template with {{ .Token }} and no clickable reset link;
set Email OTP length 6 and expiry 300 seconds, and configure custom SMTP if required by Supabase plan.
See https://supabase.com/docs/guides/auth/auth-email-templates
See https://supabase.com/docs/guides/auth/auth-smtp
Never paste SMTP credentials, OTP, password or service key into chat. Actual email delivery not tested.

REMAINING GATES / LIMITATIONS
- Full Android Gradle build, Supabase migration execution, real login, storage and all RPC transactions
  have NOT been executed in this environment. Kotlin JVM type checks used platform stubs, not Android SDK.
- FCM background push is not configured; foreground polling every 15 s with local dedup/notification
  attempts is available. Test Android notification permissions and actual sound. No background promise.
- Customer guest-session recovery remains disabled because B7 Shop recovery endpoint is not integrated.
- Session extension intentionally rejects with a clear message until extension pricing is agreed.
- Multi-device stale form versions, network failures, upload orphan cleanup, retention, pagination and
  authorization regression tests remain release gates. Version checks use latest loaded record version.
- Reports use current business hours and active maintenance blocks; historical configuration changes
  require history-aware reporting before final accounting use.
- Correction ledger adds signed adjustments to existing financial view, not edits to paid receipts.
- Re-login after app close; only remembered email persists. No password or JWT stored in plaintext.
- Do not use old UI-only patch B8.7 or B8.8 on top of B8.9.
