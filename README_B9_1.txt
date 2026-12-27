B9.1 — Graha Shop public media and guest session UX
Base: v3.2.3 + B7 public/booking/cancel/order patches + B8.11 web test code.

INSTALL
1. Stop npm run dev with Ctrl+C. Extract ZIP on D: to conserve C: space.
2. Copy contents of extracted folder (includes graha_shop) into repository root C:\Users\IDEAPAD 330\Documents\GitHub\graha_asoka. Merge/replace files only; do not delete folders.
3. In standalone PowerShell: cd "C:\Users\IDEAPAD 330\Documents\GitHub\graha_asoka\graha_shop"
4. npx tsc --noEmit ; if no errors: npm run dev
5. Open http://localhost:3000, Ctrl+F5.
6. Commit and push once QA passes. No new SQL, packages, secrets or Android build required.

CHANGES
- getPublicProducts queries product_images for non-deleted products, primary first, then sort order and ID. Signs only listed photos in private product-images bucket for 600 seconds. Missing/sign-failed photos use placeholder; storage metadata query errors are not masked as empty catalog.
- Products page reads actual Supabase data on first render (no readStore fallback).
- MediaFrame retries when the image source changes.
- Guest booking compares normalized numbers. Different numbers require explicit consent for new independent session. New cookie only installed after successful atomic RPC; previous bookings and session remain stored, but old history is unavailable from the new cookie. Use separate browser if old history must remain immediately accessible. No phone-only recovery or authorization added. B8.11 test_code and normal RPC preserved.
- Event/frame Draft stays hidden. Publish using switch Publikasikan (default Draft) in Admin; event visible only within date range inclusive WIB.

QA
- Refresh /products. Check main photos for existing products. If missing, inspect /api/public/products image_url locally (do not post signed URLs/tokens). Verify storage objects and product_images relation if signing fails.
- Publish existing event/frame and refresh home; hide again if test only. Confirm draft/expired/deleted content remains hidden.
- Use B8.11 test code for booking tests. Same WA in 08 and +62 format retains session. Different WA shows confirmation; without consent no booking created. Confirm new session and verify only new booking visible. If slot/RPC fails previous cookie unchanged. Use dummy codes and cancel active tests.
- Full TypeScript/build/browser/Supabase transactions not tested in this environment. Six files syntactically transpiled; mocked server checks passed for image primary, sold-out, missing, deleted, failure and empty, new booking, normalized phone, consent, failed booking cookie, B8.11 test code and origin/rate guards.
