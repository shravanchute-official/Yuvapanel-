# Yuvapanel Cloud Functions Template (Instant Push on Killed Apps)

By default, Yuvapanel already delivers:
- **Instant in-app & open-device updates/deletions** via Firestore real-time listeners (`/listings`, `/deleted_listings`, `/broadcast_alerts`).
- **Automatic background updates/deletions every 15 minutes** on all closed devices via Android `WorkManager` (`BackgroundListingsSyncWorker`).

If you also want **instant (sub-second) FCM push notifications and silent deletions when devices have completely killed/swiped-away the app**, deploy this Cloud Functions template to your Firebase project (**requires Firebase Blaze pay-as-you-go plan**):

## 3-Step Deployment

1. Upgrade your Firebase project (`yuvapanel-31bc5`) to the **Blaze** plan in the Firebase Console.
2. Install dependencies inside this folder:
   ```bash
   cd firebase-functions
   npm install
   ```
3. Point Firebase CLI to this directory and deploy:
   ```bash
   firebase deploy --only functions
   ```
   *(Ensure `firebase.json` includes `"functions": { "source": "firebase-functions" }` when deploying.)*

All triggers automatically bind to the named Firestore database `ai-studio-android-yuvapane-682f9637-cc4f-4dc3-a59b-28652538f60f` in `yuvapanel-31bc5` and respect user preferences on Android.
