# B8.9 — Original UI restoration + Supabase live repository

## Evidence inspected
- Actual v3.2.3 source archive and prior uploaded graha_admin.zip (all Kotlin/Gradle/XML files matched B8 base, except the two B8.8 files).
- B8 Live Operations and B8.8 Recovery ZIPs; APK v3.2.1 archive used as reference, not executed.
- Nine CSV exports including A9.3, A13.0, A14.3, A14.6, B2.1, B7.3, both Untitled snippets, graha_database_contract.csv.csv. B7.3 and B2.1 have identical 261 table/view columns; B7.3 lists 17 functions and 19 read policies; B8 RPCs applied later.
- Mega prompt, technical documentation, system prompt, shared contract v3.2. Live schema takes precedence over proposed model for adapter mapping.

## Actual changes
- Restore original GrahaAdminRoot / NavHost and original Compose screens, plus Surface and light native window background. Retire temporary LiveAdminScreen entry point.
- AppContainer instantiates LiveGrahaRepository and SupabaseAuthService directly. Legacy Room and mock source remain for historical tests, but are not initialized by the operational app container.
- Map database records and separate booking, actual session, and payment state into original entities. UTC parsed into epoch time; existing WIB/IDR formatters reused. Original dashboard/booking/order/receipt/catalog/expense/report/CMS/settings screens retained.
- Use original backend RPCs for booking creation, approval, start/end, order transitions and confirmation of onsite payments. Add explicit authenticated admin-only mutation RPC for additional CRUD, date-based maintenance, reschedule, no-show, cancellations, storage, signed adjustment ledger. Original guest RPCs are not changed.
- Real Auth password and recovery flow; no simulated OTP route. Configuration and delivery require validation.
- Remove artificial six-hour walk-in chip cap. Date-range maintenance from latest source retained. Fix empty order UI, real ding test, completed-only payment UI, custom-date report recompute.
- New unique build artifact/version. Existing workflow secrets remain SUPABASE_URL/SUPABASE_ANON_KEY.

## Checks actually performed
- Kotlin JVM 1.9.0 type compilation of actual domain models, business rules, entities, AnalyticsCalculator, transport, AuthService, SupabaseAuthService, LiveGrahaRepository and ViewModel using locally generated Android/OkHttp/JSON/lifecycle stubs: PASS. This is NOT an Android Gradle build.
- JVM checks: PostgreSQL timestamps with 6 fraction digits, UTC and +07 offset; 02:00 UTC -> 09:00 WIB; 1/2/3-hour Rp20k/Rp20k/Rp30k pricing: PASS.
- Static check repository function references and SQL operation names, XML syntax and no legacy activity entry: PASS.
- No local Android SDK/PostgreSQL runtime available. SQL parser install unavailable. SQL execution, Android build, UI rendering, and live RPC behavior NOT tested. Do not classify as production ready.

## Open issues
See README_B8_9.txt. FCM background, guest recovery and extension policy remain incomplete. Product images in Graha Shop require separate web adapter change; web deliberately untouched. Auth email template/SMTP configuration is outside the ZIP. Exact UI identity and operations require physical-phone UAT.
