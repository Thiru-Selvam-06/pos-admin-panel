# MarkOS Admin Panel

The MarkOS Admin Panel manages businesses, POS accounts, subscriptions, versioned plans, and payment records. Administrators can also review audit logs and device activity, manage access, and send announcements to POS users.

[Open the hosted admin panel](https://pos-development-7fa10.web.app/)

## Architecture

- **Admin web** — [React, TypeScript, and Vite](admin-web/package.json). Firebase Hosting serves the compiled app from `admin-web/dist`. The main admin screens use the [Functions API client](admin-web/src/lib/functions-api-client.ts).
- **Authentication** — Firebase Auth signs users in. The browser sends a Firebase ID token to the API. Administrator requests require the `admin: true` claim and an active Firestore admin profile. The API checks capabilities for individual operations.
- **Backend and data** — [Express](functions/src/index.ts) runs as the Firebase HTTPS function `api` in `asia-south1`. It uses the Firebase Admin SDK and the default Firestore database for businesses, subscriptions, plans, payments, and audit logs. Cloud Storage handles broadcast images. [firebase.json](firebase.json) defines Hosting, Functions, Firestore rules and indexes, Storage rules, and emulators.
- **Android POS integration** — The separate POS app uses the [client API](functions/src/routes/client.ts) for entitlements, device acknowledgments, notifications, and diagnostics. The API issues ES256-signed offline entitlement tickets with a maximum lifetime of 72 hours. See the [Android integration handoff](ANDROID_ADMIN_HANDOFF.md) and [connector reference](ANDROID_ADMIN_CONNECTOR.md).

## Support and recovery

- **Businesses → Status → Trash** lists removed businesses. Super Admins can restore a business to its prior status. Permanent deletion is a separate action available after 30 days. Verify the project's [backup and restore procedure](docs/runbooks/restore.md) with a disposable business.
- **Business details** includes **Restore previous owner** for transfers recorded by the current backend. **Unarchive** returns an archived business to suspended status so an admin can review it before resuming access.
- **Connected devices → View details** shows accepted endpoint requests, diagnostic reports, and device support actions. Commands wait for an Android acknowledgment. **Error Logs** filters and pages reports and allows support notes.
- Deploy the updated [Firestore indexes](firestore.indexes.json) and wait for them to be ready before deploying the Functions that query them. Follow the Android handoff before expecting remote diagnostics and automatic error reports from a physical device.

## Run locally

### Localhost with live Firebase

Use Node.js 22 and npm. Run these commands from the repository root.

```sh
npm ci --prefix packages/shared
npm run build --prefix packages/shared
npm ci --prefix admin-web
```

Copy the Firebase Web app configuration into `admin-web/.env.local`. Set the API URL to the deployed `api` function for the same Firebase project.

```dotenv
VITE_FIREBASE_API_KEY=<web API key>
VITE_FIREBASE_AUTH_DOMAIN=pos-development-7fa10.firebaseapp.com
VITE_FIREBASE_PROJECT_ID=pos-development-7fa10
VITE_FIREBASE_APP_ID=<Firebase Web app ID>
VITE_USE_EMULATOR=false
VITE_CF_API_URL=https://asia-south1-pos-development-7fa10.cloudfunctions.net/api
```

```sh
npm run dev --prefix admin-web -- --host localhost --port 5173 --strictPort
```

Open [http://localhost:5173](http://localhost:5173) and sign in with an existing Firebase administrator. Changes you save use the selected project's live data. The local frontend loads your current web code and calls the deployed API. Changes to Functions and Firestore rules take effect when those changes are rolled out to the selected Firebase project.

Set `DEFAULT_SUPER_ADMIN_EMAIL` in the Functions deployment environment if you use email-based bootstrap protection. The existing persisted `isDefaultSuperAdmin` flag also protects the designated administrator.

### Run the Functions code on localhost

To load the Functions from your checkout without an emulator or deployment, open a second PowerShell terminal at the repository root.

```powershell
npm ci --prefix functions
npm run build --prefix functions
$env:GCLOUD_PROJECT = 'pos-development-7fa10'
node -e "require('node:http').createServer(require('./functions/lib/index.js').api).listen(5002, 'localhost')"
```

Open [http://localhost:5002/health](http://localhost:5002/health) to check the local API. To test authenticated features through this process, provide Google Application Default Credentials authorized for the selected project and the project’s Functions secrets through the process environment. Set `VITE_CF_API_URL=http://localhost:5002` and restart Vite to route the localhost panel to that process. Local Functions authenticate against the chosen Firebase project and can modify its live data.

### Optional isolated environment

Use the Firebase Emulator Suite with the demo project `demo-mark-os-test` for isolated test data. You need Java 21 for the Firestore emulator and the [Firebase CLI](https://firebase.google.com/docs/cli).

### 1. Install dependencies and build

```sh
npm install -g firebase-tools
npm ci
npm ci --prefix packages/shared
npm run build --prefix packages/shared
npm ci --prefix functions
npm run build --prefix functions
npm ci --prefix admin-web
```

The root dependencies are used by the emulator admin script. Build `packages/shared` before starting the web app and rebuild Functions after backend changes.

### 2. Configure the web app and local secrets

Create or update `admin-web/.env.local` with these values. The Firebase web identifiers below are placeholders for the demo project.

```dotenv
VITE_FIREBASE_API_KEY=demo-api-key
VITE_FIREBASE_AUTH_DOMAIN=demo-mark-os-test.firebaseapp.com
VITE_FIREBASE_PROJECT_ID=demo-mark-os-test
VITE_FIREBASE_APP_ID=1:123456789:web:demo
VITE_USE_EMULATOR=true
VITE_AUTH_EMULATOR_URL=http://127.0.0.1:9099
VITE_FIRESTORE_EMULATOR_HOST=127.0.0.1
VITE_FIRESTORE_EMULATOR_PORT=8080
VITE_CF_API_URL=http://127.0.0.1:5001/demo-mark-os-test/asia-south1/api
```

`VITE_USE_EMULATOR` routes the Auth and Firestore SDKs to the emulators. Set `VITE_CF_API_URL` as well because the REST client otherwise defaults to the hosted Functions API. Restart Vite after editing the file.

Generate a development phone-hash secret and a P-256 ticket-signing key in `functions/.secret.local`. Run this once from the repository root. The command preserves an existing file by failing if it already exists. Keep the file out of version control. [Firebase Functions emulator configuration](https://firebase.google.com/docs/emulator-suite/connect_functions)

```sh
node -e "const fs = require('node:fs'); const crypto = require('node:crypto'); const { privateKey } = crypto.generateKeyPairSync('ec', { namedCurve: 'prime256v1', privateKeyEncoding: { format: 'pem', type: 'pkcs8' } }); fs.writeFileSync('functions/.secret.local', 'PHONE_HASH_SECRET=' + crypto.randomBytes(32).toString('hex') + '\nTICKET_ES256_PRIVATE_KEY=' + JSON.stringify(privateKey) + '\n', { flag: 'wx' });"
```

### 3. Start the emulators and sign in

In the first terminal, start the local services.

```sh
firebase emulators:start --project demo-mark-os-test --only auth,firestore,functions
```

Once the emulators are ready, use a second terminal to create the test admin and start Vite.

```sh
node scripts/create-admin-emulator.js
npm run dev --prefix admin-web -- --port 5173 --strictPort
```

Open [http://localhost:5173](http://localhost:5173) and sign in with the email and password printed by the script. Use the email/password form. On a fresh emulator, the first authenticated API request creates the Super Admin profile if the `admins` collection is empty. The dashboard starts with empty business data.

The [Emulator Suite UI](http://127.0.0.1:4000) shows the local Auth users and Firestore data. To verify Functions is responding, open the [local API health endpoint](http://127.0.0.1:5001/demo-mark-os-test/asia-south1/api/health). Keep the browser on `localhost:5173`, which is an allowed origin in the API.

## Tests and builds

From the repository root:

```sh
npm test --prefix admin-web
npm test --prefix functions
npm run build --prefix admin-web
```

The Firestore emulator may start with open rules because the deployment config declares multiple databases. The rules test suite explicitly loads [firestore.rules](firestore.rules). Run it with the demo Firestore emulator on port 8080:

```sh
npm ci --prefix tests
npm run test:security --prefix tests
```

The [Playwright suite](tests/e2e) and its [emulator seed script](scripts/seed-e2e.mjs) are separate from the local smoke test above. The suite's [API helper](tests/e2e/helpers/api.ts) still defaults to the former Worker URL. Set `API_BASE_URL` to the local Functions URL when using that helper against the emulators.

## More documentation

- [Admin user guide](ADMIN_USER_GUIDE.md)
- [Firebase Functions API notes](FUNCTIONS_API.md) and [route implementations](functions/src/routes)
- [OpenAPI contract and test vectors](contract) for the original API design
