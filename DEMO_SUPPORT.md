# Website demos and support account

`DataInitializer` creates `support@schooldesk.com` with role `SUPPORT` when absent. Initial development password: `Support@SchoolDesk2026!`. Use `APP_SUPPORT_EMAIL` and `APP_SUPPORT_PASSWORD` to configure initial credentials before deployment. Restarting never resets an existing password.

Deploy/restart this updated backend before connecting the website. Its `SCHOOL_API_URL` must resolve to the same API/database as the school dashboard. No production account or production database was modified during local verification.

Public `POST /api/demos` persists a validated request in `demo_enquiries`. The support account uses normal `/api/auth/login` and the existing React dashboard. `GET /api/support/demos` supports `page` (one-based, 20 records), `status`, and name/school/email `q`. It returns enquiry records and status counts. `PATCH /api/support/demos/{id}` accepts `status`, optional `supportNotes`, and the current `version` to detect conflicting edits. Updates store the actor/time.

Support and master/super admins can access the enquiry endpoints. Ordinary school roles cannot. Support is blocked from school modules; own profile and authentication remain available. The dashboard gives support an enquiry-specific landing page with search, filters, details, follow-up notes and refresh. Status changes do not send email or meeting invitations.

Database uniqueness prevents duplicate email/date/time requests; dates use IST (tomorrow through 60 days, excluding Sundays). This uses the normal JPA/PostgreSQL configuration in a deployment. The temporary local verification server used an isolated H2 file under ignored `target/`; it did not connect to production.

Verification: `mvnw.cmd -Dtest=DemoEnquiryFlowTest,DashboardCorsTest test`. Covers public submission, seeded-account login, inbox visibility/search/filter, update/audit/version conflicts, duplicates, input validation, authorisation and CORS regression.

The website's old SQLite data is retained on disk and is not automatically imported. For replicas, replace process-local IP limiting with a shared rate limiter; otherwise the gateway/backend limits apply per process. Configure operational backups and contact-data retention before public launch.
