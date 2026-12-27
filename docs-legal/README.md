# DG Tic Tac Toe Royale — Legal Website (GitHub Pages)

This folder contains the standalone static HTML/CSS legal site required for Google Play Data Safety, Privacy Policy, Terms & Conditions, Community Guidelines, Contact, and Account Deletion links.

## Deploying to GitHub Pages

1. Create a public GitHub repository named **`dg-tic-tac-toe-legal`**.
2. Copy the contents of this `docs-legal/` directory to the root of that repository (including `.nojekyll`, `index.html`, `styles.css`, `privacy-policy/`, `terms/`, `community-guidelines/`, `delete-account/`, `contact/`).
3. Update the placeholder support email in `contact/index.html`.
4. Commit and push to the `main` branch.
5. In your GitHub repository, open **Settings → Pages**:
   - **Source**: Deploy from a branch
   - **Branch**: `main`, folder `/ (root)`
   - Click **Save**.
6. Wait 1–2 minutes for deployment. Your live URLs for **`games.tictactoe.dg`** will be:
   - Hub: `https://YOUR-GITHUB-USERNAME.github.io/dg-tic-tac-toe-legal/`
   - Privacy Policy: `https://YOUR-GITHUB-USERNAME.github.io/dg-tic-tac-toe-legal/privacy-policy/`
   - Terms & Conditions: `https://YOUR-GITHUB-USERNAME.github.io/dg-tic-tac-toe-legal/terms/`
   - Community Guidelines: `https://YOUR-GITHUB-USERNAME.github.io/dg-tic-tac-toe-legal/community-guidelines/`
   - Account Deletion: `https://YOUR-GITHUB-USERNAME.github.io/dg-tic-tac-toe-legal/delete-account/`
   - Contact Us: `https://YOUR-GITHUB-USERNAME.github.io/dg-tic-tac-toe-legal/contact/`
7. Replace `YOUR-GITHUB-USERNAME` in `app/src/main/java/com/example/ui/components/CommonComponents.kt` (`LegalDocuments`) so the in-app **Open Web Link** buttons launch your live GitHub Pages site.

## Google Play Console Checklist

- **App Package ID:** `games.tictactoe.dg`
- **Privacy Policy URL:** paste `.../privacy-policy/`
- **Account Deletion URL (Data Safety → Account Deletion):** paste `.../delete-account/`
- **Data Safety disclosures:** mark Email, Name, User ID, App Activity (matches/themes/chat), and Device/Ad ID (Google AdMob) as encrypted in transit and deletable upon request.
- **Notifications (`POST_NOTIFICATIONS`):** optional runtime prompt on Android 13+ (friend invites, live play alerts, leaderboard rank drop alerts, and up to 5/day AI reminders with 10 PM–8 AM quiet hours).
- **Ads declaration:** declare that the app contains ads (Google AdMob).
- **`.nojekyll`:** included so GitHub Pages serves every folder and CSS file directly without Jekyll filtering.
