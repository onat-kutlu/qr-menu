# QR Menu Business & User Operations Handbook

**Audience:** Product owners, company owners, platform operators, QA testers, and business stakeholders.

**Purpose:** This document explains what each user can do in the QR Menu application, which business rules govern those actions, what other users see after an action, and how to test the complete product flow from a browser.

**Maintenance rule:** This is the business source of truth for the current product behavior. Whenever a role, page, status, permission, validation rule, or workflow changes, update this document in the same change set as the product change.

**Current scope:** Multi-company, multi-restaurant MVP implementation. The 2026-12-16 non-Docker backend/frontend quality gate passed, but a real Docker/VPS/browser run was not completed in that evidence window because the Docker daemon was unavailable. “Running on VPS” is therefore not a current acceptance claim.

## Verified implementation baseline (2026-12-16)

- Platform authority comes **only** from `users.global_role`: `SUPER_ADMIN` or `ADMIN`.
- Company membership roles are only `COMPANY_ADMIN` or `COMPANY_USER`.
- Company User restaurant access is explicit `restaurant_users` permission data.
- PDF upload and logo upload are multipart-only.
- API responses do not expose physical PDF/logo paths.
- Approval and publication are separate; only platform admins approve PDFs, while platform admins or the relevant Company Admin can publish approved PDFs.
- Quota usage is UTC-month based and a rejected upload refunds only its current month.
- Old restaurant slugs remain in a global registry and permanently redirect.
- Docker/browser and VPS/TLS acceptance remains open when not actually executed.

---

## 1. Product Overview

QR Menu allows a platform team to manage companies, company users, restaurants, and PDF menus. A company can own multiple restaurants. Each restaurant can have menus in multiple languages. Customers access a restaurant through a QR code and see only menus that have been approved and published.

The central business chain is:

```text
Platform access
  -> Company
  -> Company membership
  -> Restaurant
  -> Restaurant approval
  -> PDF menu upload
  -> PDF approval
  -> PDF publish
  -> QR/public landing page
  -> Customer menu open
  -> Analytics activity
```

A menu can be uploaded before it is public. Uploading alone never makes a menu visible to customers. The menu must pass the approval and publishing steps.

---

## 2. User Types and Meaning

### 2.1 SUPER_ADMIN — Platform Owner

The `SUPER_ADMIN` is the highest-level platform user. This role manages the platform itself rather than only one company.

A Super Admin can:

- Sign in to the platform administration area.
- View the platform dashboard.
- View and manage companies.
- Create companies.
- Change company status.
- View all users.
- Create platform-managed company users.
- Change company membership roles.
- Deactivate users.
- View all restaurants.
- Change restaurant status and quota.
- Review restaurant approval requests.
- Approve or reject restaurants.
- View all PDF approval items.
- Preview PDF files before approval.
- Approve or reject PDF menus.
- Publish approved menus.
- View analytics summary information.
- View and operate slug approval workflows.
- Use the company workspace when the account also has company memberships.
- Global role alone does not create a company membership; company-scoped
  operations still follow membership/service checks.

The Super Admin is the primary recovery and operational owner of the system.

### 2.2 ADMIN — Platform Operator

The `ADMIN` is a platform operations user. The role is intended for day-to-day review and approval work.

An Admin can:

- Sign in to the platform administration area.
- View the platform dashboard.
- Read company, user, and restaurant lists.
- View analytics summary information.
- Review restaurant approval requests.
- Approve or reject restaurants.
- Review PDF approval items.
- Preview PDF files before approval.
- Approve or reject PDF menus.
- Publish approved menus.
- Approve slug change requests.
- Read audit activity shown in the platform screens.
- Change company status.
- Change restaurant status and monthly upload quota.

The Admin is not the owner of a company. Company ownership and company user management belong to `COMPANY_ADMIN` users or, where applicable, the Super Admin. Sensitive cross-platform write operations such as creating platform-managed users or deactivating users are reserved for the Super Admin.

### 2.3 COMPANY_ADMIN — Company Owner / Company Administrator

The `COMPANY_ADMIN` owns or manages one or more companies. This is the primary business user for company operations.

A Company Admin can:

- Sign in to the company workspace.
- Switch between companies assigned to the account.
- View company information.
- View restaurants belonging to the selected company.
- Create a new restaurant for a selected company.
- View the restaurant approval status.
- Create company users for a selected company.
- View company users.
- Create, update and deactivate restaurant permission assignments for active Company Users.
- Upload PDF menus for accessible restaurants.
- See uploaded menu versions and their statuses.
- Publish an approved menu for an accessible restaurant.
- Generate a QR code for an accessible restaurant.
- Use the public URL to verify the customer experience.

A newly created restaurant is not immediately public. It starts as pending approval and must be reviewed by a platform Admin or Super Admin.

A Company Admin can manage multiple restaurants under a company. A Company Admin may also be associated with multiple companies. The active company selection in the workspace determines which company’s restaurants, users, and menus are shown.

### 2.4 COMPANY_USER — Company Staff User

The `COMPANY_USER` is an operational company employee with limited company-level access.

A Company User can:

- Sign in to the company workspace.
- View the company and restaurant information available to the account.
- Select an accessible company and restaurant when the account has more than one.
- Upload PDF menus for restaurants to which the user has upload access.
- View menu history and menu statuses for accessible restaurants.
- Generate QR codes for accessible restaurants.
- View the public result of a published menu.

A Company User cannot:

- Create companies.
- Create company users.
- Approve restaurants.
- Approve PDF menus.
- Reject platform approval items.
- Change platform roles.
- Deactivate platform users.

The exact restaurant visibility for a Company User depends on the restaurant access assigned to that user. A company membership alone does not automatically grant every restaurant-level permission.

The closed assignment permission set is `VIEW_RESTAURANT`, `VIEW_MENU`,
`UPLOAD_MENU`, and `VIEW_QR_CODE`. Assignments are available only for active
Company Users; removing membership or promoting the user to Company Admin
deactivates existing assignments.

### 2.5 Public Visitor — Customer

A public visitor does not sign in. The visitor usually arrives by scanning a restaurant QR code.

A public visitor can:

- Open the restaurant landing page.
- See the restaurant name, logo or initials, address, and phone number when available.
- See only languages with a currently published menu.
- Select a language.
- Open the published PDF menu in the browser.

A public visitor cannot see:

- Pending restaurants.
- Inactive restaurants.
- Rejected menus.
- Approved but not yet published menus.
- Private company or platform screens.
- Physical storage paths.

---

## 3. Role Hierarchy and Practical Rules

The platform has two kinds of authority:

1. **Platform authority:** `SUPER_ADMIN` and `ADMIN`.
2. **Company authority:** `COMPANY_ADMIN` and `COMPANY_USER` within assigned company and restaurant scope.

A platform role is global and is stored only in `users.global_role`. A company role is related to a `company_users` membership and never promotes itself into platform authority. If a user has a global platform role, it determines platform screen access.

The interface may hide buttons for convenience, but the server is the final authority. A user must not assume that manually opening a URL grants access.

The most important separation is:

- Company users create and prepare business content.
- Platform admins review and approve content.
- Platform admins or the relevant Company Admin publish approved content. Company User never publishes.
- Public visitors see only the final published result.

### 3.1 ADMIN / SUPER_ADMIN matrix

| Operation | ADMIN | SUPER_ADMIN |
|---|---:|---:|
| Dashboard, analytics, audit and platform lists | Yes | Yes |
| Company status update | Yes | Yes |
| Company create/deactivate | No | Yes |
| User create, membership-role update, deactivate | No | Yes |
| Restaurant approval/rejection/status/quota | Yes | Yes |
| PDF preview/approval/rejection and slug approval | Yes | Yes |
| Publish approved PDF | Yes | Yes |
| Restaurant user assignment/list/permission update | Yes | Yes |

The matrix is server-enforced; hidden UI controls are not the security boundary.

---

## 4. Screen-by-Screen Business Guide

## 4.1 Login Screen

**URL:** `/login`

### What it does

The login screen authenticates a user and sends the user to the correct workspace.

### Expected behavior

- English is the default language.
- The language switcher changes the visible interface language.
- Invalid credentials show a localized error.
- A successful platform login goes to `/dashboard`.
- A successful company login goes to `/dashboard/company`.
- A user without permission for a requested page is redirected to an unauthorized screen.

### Business impact

Login determines the role and company context used by every later screen. If a user changes role or is deactivated, the next login reflects the new state.

---

## 4.2 Platform Dashboard

**URL:** `/dashboard`

**Available to:** `SUPER_ADMIN`, `ADMIN`

### What it shows

- Total companies.
- Total restaurants.
- Pending PDF count.
- Today’s landing views.
- Today’s menu opens.
- Top restaurants by recorded activity.
- Recent audit activity.

### Business meaning

The dashboard is an operational overview. It is not a full historical reporting system. The activity cards focus on current/today-oriented values and the top restaurant list summarizes recorded events.

### Cross-role effects

- A company created by a Super Admin changes company totals.
- A new restaurant changes restaurant totals and pending counts.
- A restaurant approval changes pending and active counts.
- A menu upload increases pending PDF activity.
- A public landing or menu open increases analytics values.
- Mutations performed by authorized users may appear in recent audit activity.

---

## 4.3 Companies Screen

**URL:** `/dashboard/companies`

**Available to:** `SUPER_ADMIN`, `ADMIN` as platform screens; write operations are restricted by platform authority.

### Available actions

- Search companies by name or slug.
- View company status.
- Create a company where the current role allows it.
- Activate or deactivate a company where the current role allows it.

### Company creation rule

A company must have a unique slug. The slug is used as a stable business identifier and must not conflict with another company.

### Cross-role effects

When a Super Admin creates a company:

- The creator becomes associated with the company as its Company Admin.
- The company becomes available in company selection screens for that account.
- Company users and restaurants can subsequently be created under that company.

When a company is deactivated:

- Company operations should be treated as unavailable.
- Company users may no longer be able to use company workflows normally.
- Public restaurant availability is affected when the restaurant/company is no longer active.

---

## 4.4 Users Screen

**URL:** `/dashboard/users`

**Available to:** `SUPER_ADMIN`, `ADMIN` for platform user visibility; sensitive user mutations are restricted to `SUPER_ADMIN`.

### Available information

- User name and email.
- Companies associated with the user.
- Company membership roles.
- Global platform role when present.
- Active/inactive status.
- Email verification status.

### Available actions

- Create a company user from the platform screen where allowed.
- Select the target company from a company list; company ID should not be typed manually.
- Select a company role.
- Change a company membership role where allowed.
- Deactivate a user where allowed.

### Role display rule

A platform user with `SUPER_ADMIN` or `ADMIN` must never be shown as `COMPANY_USER` merely because the user has no company membership. The platform role is displayed as the primary role.

### Cross-role effects

- Creating a user gives that person a login identity.
- Assigning `COMPANY_ADMIN` gives company-management capabilities for the selected company.
- Assigning `COMPANY_USER` gives operational company access but not approval authority.
- Deactivating a user prevents normal future use of the account.
- Changing a company role changes what that user sees and can do at the next authenticated session/role refresh.

---

## 4.5 My Company Screen

**URL:** `/dashboard/company`

**Available to:** `COMPANY_ADMIN`, `COMPANY_USER`

### What it shows

- All companies assigned to the account.
- The role held in each company.
- Company status.
- Selected company workspace.
- Number of restaurants in the selected company.
- Active restaurant count.
- Restaurants waiting for approval.

### Multi-company rule

A user may be associated with more than one company. The selected company is the active business context for company users, restaurants, menus, and QR operations.

Changing the selected company must change the visible restaurant and user lists. A user must not accidentally create or upload content under the wrong company.

### Cross-role effects

This screen is mostly an overview. Selecting a company changes the context used by later actions; it does not itself mutate business data.

---

## 4.6 Company Restaurants Screen

**URL:** `/dashboard/company/restaurants`

**Available to:** company members according to tenant scope. Restaurant creation is specifically for an active `COMPANY_ADMIN`; a global platform role alone is not a company membership.

### Available actions

- Select a company.
- View all restaurants available in that company context.
- See restaurant name, slug, status, and upload quota usage.
- Create a restaurant when the current user is allowed.

### Creating a restaurant

Required business information:

- Company.
- Restaurant name.
- URL slug.
- Optional address.
- Optional phone.

The slug must use lowercase letters, numbers, and hyphens. The slug must be unique within the business rules.

### Restaurant lifecycle

```text
Created
  -> PENDING_APPROVAL
  -> ACTIVE after platform approval
  -> INACTIVE if rejected/deactivated
```

### Cross-role effects

After a Company Admin creates a restaurant:

- The restaurant appears in the company restaurant list.
- It appears in the platform approval queue.
- It is not yet a normal public restaurant.
- Company users cannot treat it as public until it is approved and active.

After an Admin or Super Admin approves it:

- The restaurant becomes active.
- Upload permission is not itself gated by restaurant status, so an authorized
  user may have uploaded a menu while the restaurant was still pending.
- The restaurant becomes eligible for public landing visibility.
- It becomes visible to authorized company users.

After rejection:

- The restaurant does not become public.
- The rejection reason should be communicated to the company owner outside or through the agreed business process.

---

## 4.7 Company Users Screen

**URL:** `/dashboard/company/users`

**Available to:** Company members; creation is primarily for `COMPANY_ADMIN`.

### Available actions

- Select a company.
- View users associated with that company.
- See membership role.
- See active/inactive status.
- See email verification state.
- Company Admin can create a company user.

### New company user

A Company Admin supplies:

- Email.
- Temporary password.
- First name when available.

The new user is attached to the selected company as a company employee/user. The new user does not receive platform approval authority.

### Cross-role effects

- The new user can sign in after creation.
- The new user sees the company workspace rather than the platform administration workspace.
- The new user’s restaurant access determines which restaurants can be operated.
- The Company Admin remains responsible for the company membership and should deactivate or remove access when employment ends.

---

## 4.8 Company Menus Screen

**URL:** `/dashboard/company/menus`

**Available to:** `COMPANY_ADMIN`, `COMPANY_USER` with upload access.

### Selection flow

1. Select the company.
2. Select an available restaurant.
3. Select menu language.
4. Select a PDF file.
5. Upload the PDF.
6. Review menu history and statuses.

Restaurant ID is not a manual business input anymore. It is selected from the restaurants available to the active company.

### Upload rules

- The file must be a PDF.
- Upload request is `multipart/form-data` with `file`, `restaurantId`, and `language`.
- The file must pass PDF validation.
- Spring multipart limit is 10 MB and the application PDF page limit is 30 unless overridden in configuration.
- A file with the same hash cannot be uploaded again for the same restaurant.
- `menu_upload_limits` is authoritative. The period starts on the first day of the UTC month and usage rolls to zero in a new period.
- A successful upload consumes one unit; rejection refunds one unit only if its `quota_period_start` is still current.
- The uploaded menu starts as `PENDING_APPROVAL`.
- Uploading a menu does not make it public.

### Menu history

The screen shows business information, not physical storage details:

- Menu language.
- Version number.
- Status.
- Creation time.
- Publish action when the menu is approved.

Physical filesystem paths must not be used as business information.

Logo upload uses the separate `POST /api/restaurants/{id}/logo/upload`
multipart endpoint with field `logo`; PNG/JPEG/WEBP and 2 MB maximum are
accepted. The public page displays persisted logos, but the current company UI
does not yet expose a logo upload form.

### Menu status lifecycle

```text
PENDING_APPROVAL
  -> APPROVED
  -> LIVE

PENDING_APPROVAL
  -> REJECTED

LIVE
  -> ARCHIVED when another menu for the same restaurant and language is published
```

### Cross-role effects

After upload:

- Platform Admins see a pending PDF approval item.
- The company can see the uploaded version and pending status.
- Public visitors cannot see the menu.

After approval:

- The menu becomes eligible for publishing.
- It is still not public until published.

After publish:

- The menu becomes the public menu for its restaurant and language.
- Any previous LIVE menu for the same restaurant and language is archived.
- Public landing language options may change.
- Customers can open the menu from the QR landing page.

### Single LIVE rule

For one restaurant and one language, only one menu can be LIVE at a time. Publishing a new approved menu replaces the old LIVE menu for that same language.

---

## 4.9 Company QR Screen

**URL:** `/dashboard/company/qr`

**Available to:** Authorized company users for accessible restaurants.

### Available actions

- Select company.
- Select restaurant.
- Generate a QR preview.
- Use the QR content to open the public restaurant landing page.

The QR represents the restaurant slug, not a specific PDF version. This is intentional: when a menu is replaced and published, the QR does not need to be reprinted.

### Cross-role effects

- QR generation itself does not publish a restaurant or menu.
- The QR becomes useful to customers only after the restaurant is active and at least one menu language is LIVE.
- Replacing a LIVE menu keeps the same QR working.
- A slug change must preserve old QR behavior through the agreed redirect/canonical behavior.

---

## 4.10 Platform Approvals Screen

**URL:** `/dashboard/approvals`

**Available to:** `ADMIN`, `SUPER_ADMIN`

This is the main platform review workspace.

### Restaurant approvals

Platform operators can review restaurant approval requests and:

- Approve the restaurant.
- Reject the restaurant with a reason where supported.

Approval changes the restaurant from pending to active. Rejection prevents public use.

### PDF approvals

Platform operators can:

- Filter PDF items by status.
- Preview the PDF before deciding.
- Approve a pending PDF.
- Reject a pending PDF with category and reason.
- Publish an approved PDF.

### Important distinction

- **Approve** means the content passed review.
- **Publish** means the approved content becomes the public LIVE menu.

These are separate business actions.

### Cross-role effects

- Company users see pending/approved/live status changes after refresh.
- An approved menu still remains private until publish.
- A published menu appears on the public landing page.
- A rejected menu is not available to customers.
- The action is expected to be visible in audit activity.

---

## 4.11 Analytics Screen

**URL:** `/dashboard/analytics`

**Available to:** `ADMIN`, `SUPER_ADMIN`

### What it shows

- Today’s landing views.
- Today’s menu opens.
- Menu open rate.
- Top restaurants by activity.
- Recent activity summary.

### Business interpretation

- A landing view means a customer opened the restaurant landing page.
- A menu open means a customer selected/opened a published menu.
- A menu open is not the same as a QR scan count unless the scan leads to the landing page.
- Analytics are anonymous/operational metrics, not a customer identity system.
- The browser `visitId` is stored in localStorage and deduped per event type,
  restaurant, language and local calendar day. Requests without `visitId` are
  not deduped.
- Analytics stores an IP hash rather than plaintext IP identity.
- Conversion uses distinct landing visits that later opened a valid menu for
  the same restaurant/day; if no distinct landing visits exist, the dashboard
  falls back to raw event counts.

### Expected effects

- Opening a public landing page creates a landing activity event.
- Opening a language-specific PDF creates a menu-open activity event.
- Failed public requests should not be treated as successful menu opens.

---

## 4.12 Public Restaurant Landing Page

**URL:** `/qr/menu/{restaurant-slug}`

**Available to:** Everyone; no login required.

### Customer experience

1. Customer scans a QR code.
2. Restaurant landing page opens.
3. Restaurant name and available contact information appear.
4. Only languages with LIVE menus are displayed.
5. Customer selects a language.
6. Browser opens the published PDF.

### Public business rules

- Inactive or unknown restaurants show an unavailable state.
- Restaurants with no LIVE menu show a no-menu state.
- Approved but unpublished menus do not appear.
- Rejected and archived menus do not appear.
- The public page must not expose physical file paths.
- The public page records anonymous usage activity.
- Public access is rate limited.
- Historical slugs remain registered and permanently redirect. Metadata/logo
  use 301; open/PDF use 308.

### QR stability

The QR points to the restaurant slug, not a menu file. Publishing a new menu should not require a new QR code.

---

## 5. End-to-End Business Workflows

## 5.1 Company Onboarding

1. Super Admin creates a company.
2. The company receives an active business identity and unique slug.
3. The creator is associated with the company as Company Admin.
4. Company Admin signs in and selects the company.
5. Company Admin creates company users.
6. Company users sign in and work only within their assigned scope.

**Failure cases:** duplicate company slug, invalid company data, unauthorized company creation.

## 5.2 Restaurant Onboarding

1. Company Admin selects a company.
2. Company Admin creates a restaurant.
3. Restaurant becomes `PENDING_APPROVAL`.
4. Platform Admin reviews the request.
5. Platform Admin approves or rejects it.
6. Approved restaurant becomes active and can enter menu workflows.

**Business effect:** a restaurant should not be presented to customers before approval and activation.

## 5.3 Menu Upload and Publication

1. Company user selects company and restaurant.
2. User selects language.
3. User uploads a PDF.
4. System validates the multipart PDF, hash and UTC quota rules.
5. Menu becomes `PENDING_APPROVAL`.
6. Platform Admin previews the PDF.
7. Platform Admin approves or rejects it.
8. Approved menu is published by an authorized user.
9. Previous LIVE menu for the same restaurant/language becomes archived.
10. Public landing page exposes the language.
11. Customer opens the PDF.

## 5.4 Replacing a Live Menu

1. Upload a new PDF for the same restaurant and language.
2. New version remains pending.
3. Approve it.
4. Publish it.
5. Previous LIVE version becomes archived.
6. QR code remains unchanged.
7. Customers see the new version.

## 5.5 Multi-language Menus

A restaurant may have independent LIVE menus for different languages:

```text
Restaurant A + Turkish -> one LIVE menu
Restaurant A + English -> one LIVE menu
Restaurant A + German -> one LIVE menu
```

Publishing a Turkish menu must not archive the English menu. It only replaces the previous Turkish LIVE menu.

## 5.6 Company User Lifecycle

1. Company Admin creates a company user.
2. User signs in with the assigned credentials.
3. User sees the company workspace.
4. User operates only within assigned company/restaurant access.
5. Company Admin can stop access by deactivating/removing membership through the supported business workflow.
6. The user should no longer be able to perform normal operations after deactivation.

## 5.7 QR and Public Customer Journey

```text
QR scan
  -> public restaurant landing
  -> landing view recorded
  -> customer chooses language
  -> LIVE PDF opened
  -> menu open recorded
```

If no LIVE language exists, the customer sees a clear unavailable/no-menu state instead of a broken internal error.

---

## 6. Business Rules Checklist

### Companies

- Company slug must be unique.
- Company status affects company operations.
- A company can have multiple restaurants.
- A user may be associated with multiple companies.
- Active company selection controls company workspace context.

### Users

- Email identifies the login account.
- Passwords are never displayed after creation.
- Platform roles and company roles are different concepts.
- Platform Admin roles must not display as Company User.
- Deactivated users cannot continue normal authenticated operations.
- Logout revokes and blacklists the presented JWT; password change/reset
  revokes all active JWTs for the account.

### Restaurants

- Restaurant slug follows the allowed URL format.
- A new restaurant starts pending approval.
- Only approved/active restaurants are intended for public use.
- A company can own multiple restaurants.
- Restaurant access may be narrower than company membership for Company Users.

### Menus

- Only PDF files are accepted.
- File size, page count, file integrity, and duplicate hash rules apply.
- Upload quota applies per restaurant and UTC month, with same-month rejection refund.
- Upload starts in pending approval.
- Approval and publish are separate actions.
- Only one LIVE menu is allowed for each restaurant/language pair.
- Publishing a new version archives the prior LIVE version for that same language.
- A published menu must have a real file available in storage.

### Public Access

- Public visitors do not authenticate.
- Only active restaurants are public.
- Only LIVE menu languages are displayed.
- Physical storage paths are never business-facing information.
- Public and login/PDF requests are rate limited.
- Backend Redis limiting is fail-closed (503); Nginx adds edge limits.
- Temporary IP/HTTP is an MVP test exception, never production acceptance.

### QR Codes

- QR content points to the restaurant public slug.
- QR does not point directly to a specific PDF version.
- Replacing a menu does not require QR regeneration.

### Analytics

- Landing view is recorded when the public landing page is successfully requested.
- Menu open is recorded when a valid LIVE menu is opened.
- Analytics do not reveal customer identity.
- Failed requests should not count as successful menu opens.
- Same `visitId`/event/restaurant/language/day is deduped.

### Languages

- English is the default UI language.
- Turkish is available through the language switcher.
- English screens must not show Turkish browser-native file picker labels or Turkish fallback messages.
- Menu language and interface language are separate concepts.

---

## 7. Role-Based Testing Matrix

### SUPER_ADMIN test pass

- Login successfully.
- Open dashboard.
- Open companies.
- Create or update a company.
- Open users and verify platform roles are displayed correctly.
- Open restaurants and approval queue.
- Preview, approve, reject, and publish a menu.
- Open analytics.
- Verify public QR result after publishing.

### ADMIN test pass

- Login successfully.
- Read platform lists.
- Review restaurant approvals.
- Review and preview PDF approvals.
- Approve/reject menus.
- Publish an approved menu where allowed.
- Confirm that sensitive Super Admin-only user management controls are unavailable.
- Open analytics.

### COMPANY_ADMIN test pass

- Login successfully.
- Select each assigned company.
- Confirm restaurants change with company selection.
- Create a restaurant.
- Confirm the restaurant starts pending.
- View company users.
- Create a company user.
- Upload a menu for an active restaurant.
- See menu status/history.
- Publish an approved menu.
- Generate a QR code.
- Open the public QR page.

### COMPANY_USER test pass

- Login successfully.
- Confirm only company workspace is available.
- Select an assigned company and restaurant.
- Upload a menu if upload permission exists.
- View menu history/status.
- Generate a QR code if permitted.
- Confirm platform approval pages are not accessible.
- Confirm company creation, user creation, and approval actions are unavailable.

### Public visitor test pass

- Open a QR URL without login.
- Confirm restaurant information renders.
- Confirm only LIVE languages appear.
- Open each LIVE language.
- Confirm the browser displays the PDF.
- Test an inactive restaurant.
- Test a restaurant with no LIVE menu.
- Test a non-existent slug.
- Confirm no physical storage path is shown.

---

## 8. Expected Status and Cross-Role Effects

### Restaurant status

- `PENDING_APPROVAL`: company can prepare the restaurant, platform must review it, public customers should not use it as an active restaurant.
- `ACTIVE`: company operations and public menu flow can proceed.
- `INACTIVE`: the restaurant is not normally available to the public.

### Menu status

- `PENDING_APPROVAL`: uploaded by company, waiting for platform review.
- `APPROVED`: passed platform review, waiting for publish.
- `LIVE`: visible to public visitors for its language.
- `REJECTED`: not publishable until a new upload is created.
- `ARCHIVED`: old version retained for history but not shown publicly.

### Action impact summary

- **Create company:** adds a new business workspace.
- **Create user:** adds a new login and membership.
- **Change role:** changes the user’s visible workspace and allowed actions.
- **Create restaurant:** creates pending work for platform operators.
- **Approve restaurant:** enables active restaurant operations.
- **Upload PDF:** creates pending review work and consumes quota.
- **Approve PDF:** allows publish but does not yet expose it publicly.
- **Publish PDF:** changes public customer experience and archives the prior same-language LIVE version.
- **Reject PDF:** prevents the uploaded version from becoming public and refunds
  one quota use when the upload belongs to the current UTC period.
- **Generate QR:** creates a customer entry point but does not publish content by itself.
- **Open public page:** creates landing analytics.
- **Open PDF:** creates menu-open analytics.

---

## 9. Partner Bug Reporting Guide

When reporting a bug, include:

1. **Role:** for example `COMPANY_ADMIN`.
2. **Screen URL:** for example `/dashboard/company/menus`.
3. **Selected company and restaurant:** do not include passwords.
4. **Exact action:** what was clicked or submitted.
5. **Expected result:** what should have happened.
6. **Actual result:** what happened instead.
7. **Status shown:** pending, approved, live, rejected, or other.
8. **Browser and device:** Chrome/macOS, Safari/iPhone, etc.
9. **Screenshot:** include the visible page, not secrets.
10. **Console/network error:** copy the status code and message if available.
11. **Reproduction frequency:** always, sometimes, or once.

### Bug report template

```text
Role:
Screen URL:
Company:
Restaurant:
Action:
Expected result:
Actual result:
Status before action:
Status after action:
Browser/device:
Console or network error:
Reproduction steps:
Screenshot attached: yes/no
```

Do not send:

- Passwords.
- JWT tokens.
- Private SSH keys.
- `.env` contents.
- Internal data exports.
- Private customer data.

---

## 10. Change Management Rule

When a business rule changes, update all of the following in the same change:

1. The affected screen behavior.
2. The affected role section.
3. The affected end-to-end workflow.
4. The business rules checklist.
5. The cross-role impact summary.
6. The role-based test pass.
7. Any test credentials or test setup instructions that changed.

Every business change should answer:

- Which role can start the action?
- What must be true before the action?
- What status exists before and after?
- Which other roles see a changed result?
- Does the public customer experience change?
- Can the action be repeated safely?
- What happens if the action is rejected or fails?

This document should be reviewed before accepting changes to roles, company scope, restaurant lifecycle, menu statuses, publishing, QR behavior, public access, or analytics.

---

## 11. Current Known Product Boundaries

- Email verification and password recovery may use MVP/test behavior rather than production email delivery.
- Analytics currently focuses on daily operational summary values rather than a full historical reporting suite.
- MVP storage is local and persisted through host bind mounts; external object storage/CDN is a later operational decision.
- Production requires real DNS, valid TLS certificate/key, HTTPS redirect/HSTS and deployment smoke. Temporary IP/HTTP is only a test exception.
- Production TLS is terminated at public `nginx-tls.conf`; the private Docker
  backend upstream remains HTTP and `application-prod.yml` explicitly disables
  backend server SSL. Real TLS certificate/domain smoke remains mandatory.
- `.env` rate variables do not configure Java’s fixed limits today.
- The company UI has no logo upload form, although the secured multipart backend endpoint exists.
- The public browser experience depends on the restaurant being active and having at least one LIVE menu language.
- 2026-12-16 evidence: 168 executed backend tests passed, 2 Docker tests skipped; 34 frontend tests passed; build/type/lint passed. Compose/Playwright/VPS were not executed because Docker daemon was unavailable.

**Document owner:** Product owner / platform owner.

**Last updated:** 2026-12-16
