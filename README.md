# Heaton Auto Repairs – Garage Management System (Android)

Native Android application using Kotlin and Jetpack Compose. This extends the original Heaton Auto Repairs repair-price calculator.

## Included features
- First-launch PIN creation and PIN-protected app access.
- Customer records with telephone, email and address.
- Vehicle records linked to customers (registration, make, model and mileage).
- Repair quotes with labour, hourly rate, parts, call-out/travel, discount and optional VAT.
- Quote-to-invoice conversion with numbered invoice records.
- PDF invoice generation and Android sharing chooser (WhatsApp, email and other compatible apps).
- Payment recording for cash, card, bank transfer or other; part-payments and outstanding balances.
- Job cards created from converted quotes, with job status, mileage and completion notes.
- Dashboard showing customers, active jobs, payments and outstanding balances.
- Local app-private storage and manual JSON backup/restore through Android's document picker. Choose Google Drive in the picker to store a cloud copy.

## Build an APK with GitHub Actions
1. Upload the contents of this project folder to the root of a GitHub repository.
2. Open the repository's **Actions** tab.
3. Run **Build Android APK** (or push to `main` / `master`).
4. When the workflow completes, download the `Heaton-Auto-Repairs-debug-APK` artifact.
5. Extract it and install `app-debug.apk` on your Android phone. Android may ask you to allow installs from the file manager/browser.

The workflow builds a debug APK for testing. A Play Store release needs a separately signed release build.

## First use
- On first launch, create a PIN of 4–8 digits and confirm it.
- Add a customer and (optionally) their vehicle.
- Create a quote. Convert it to an invoice to create the matching job card.
- Open Invoices to record deposits or later payments and share a PDF invoice.
- Open More → Export backup to Drive / files to save a JSON backup. Use Restore from backup on a new device.

## Important backup note
Cloud backup in this version is user-initiated: export the backup file and choose Google Drive or another document provider. It does not silently synchronise in the background. Keep backup files private because they contain customer information. The app stores records locally in its private application preferences. PIN protection is an app access screen, not device-level encryption of exported backup files.

## Business details currently shown
Heaton Auto Repairs · 49 Rice Hey Road, CH44 0DX · 07762 904126 · peteruzumaki2@gmail.com · https://heaton-auto-repairs.netlify.app/

Package: `uk.co.heatonautorepairs.calculator` · Version: `2.0`
