# Copy to commerce.local.ps1. These are PUBLIC identifiers only, never private keys.
$env:ANCHOR_COMMERCE_ENABLED = 'true'
$env:ANCHOR_API_URL = '' # Deployed public Cloud Run HTTPS base URL (no /v1 suffix)
$env:ANCHOR_FIREBASE_API_KEY = '' # Firebase Android app Web API key, not a service-account key
$env:ANCHOR_FIREBASE_APP_ID = '' # Firebase Android App ID (1:...:android:...)
$env:ANCHOR_FIREBASE_PROJECT = '' # Firebase project ID
$env:ANCHOR_ENTITLEMENT_PUBLIC_KEY = '' # Base64 DER SubjectPublicKeyInfo, generated from separate RSA key
