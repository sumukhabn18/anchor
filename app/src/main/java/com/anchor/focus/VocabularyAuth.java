package com.anchor.focus;

import android.content.Context;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;
import java.io.IOException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/** Dedicated anonymous identity for vocabulary. Called only from lookup workers. */
final class VocabularyAuth {
    private static FirebaseAuth auth;
    private VocabularyAuth() {}

    private static synchronized FirebaseAuth get(Context context) {
        if (auth == null) {
            FirebaseApp app;
            try {
                app = FirebaseApp.getInstance("anchor-vocabulary");
            } catch (IllegalStateException missing) {
                FirebaseOptions options = new FirebaseOptions.Builder()
                        .setApplicationId(BuildConfig.ANCHOR_FIREBASE_APP_ID)
                        .setApiKey(BuildConfig.ANCHOR_FIREBASE_API_KEY)
                        .setProjectId(BuildConfig.ANCHOR_FIREBASE_PROJECT).build();
                app = FirebaseApp.initializeApp(context.getApplicationContext(), options, "anchor-vocabulary");
            }
            auth = FirebaseAuth.getInstance(app);
        }
        return auth;
    }

    private static synchronized FirebaseUser user(FirebaseAuth auth) throws Exception {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            user = Tasks.await(auth.signInAnonymously(), 7, TimeUnit.SECONDS).getUser();
        }
        if (user == null) throw new IOException("Vocabulary sign-in did not complete.");
        return user;
    }

    static String accountId(Context context){
        FirebaseUser current=get(context).getCurrentUser();
        return current==null?"":current.getUid();
    }

    static String token(Context context, boolean forceRefresh) throws Exception {
        FirebaseAuth auth = get(context);
        FirebaseUser user = user(auth);
        try {
            return idToken(user, forceRefresh);
        } catch (ExecutionException e) {
            if (!(e.getCause() instanceof FirebaseAuthInvalidUserException)) throw e;
            FirebaseAuthInvalidUserException invalid = (FirebaseAuthInvalidUserException)e.getCause();
            if (!user.isAnonymous() || !"ERROR_USER_NOT_FOUND".equals(invalid.getErrorCode())) throw e;
            synchronized (VocabularyAuth.class) {
                if (user.equals(auth.getCurrentUser())) auth.signOut();
            }
            return idToken(user(auth), false);
        }
    }

    private static String idToken(FirebaseUser user, boolean refresh) throws Exception {
        String token = Tasks.await(user.getIdToken(refresh), 6, TimeUnit.SECONDS).getToken();
        if (token == null || token.isEmpty()) throw new IOException("Vocabulary session could not be verified.");
        return token;
    }
}
