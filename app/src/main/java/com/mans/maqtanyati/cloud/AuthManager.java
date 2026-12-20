package com.mans.maqtanyati.cloud;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.os.CancellationSignal;

import androidx.annotation.NonNull;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.NoCredentialException;

import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.mans.maqtanyati.BuildConfig;

import java.util.concurrent.Executor;

/** تسجيل الدخول: إيميل وباسورد، أو حساب جوجل (نفس تدفق مصروفي). */
public final class AuthManager {

    public interface Callback {
        void ok(FirebaseUser user);

        void fail(String message);
    }

    private AuthManager() {
    }

    private static FirebaseAuth auth() {
        return FirebaseAuth.getInstance();
    }

    public static void signIn(String email, String password, Callback cb) {
        String e = email == null ? "" : email.trim();
        String p = password == null ? "" : password;
        if (e.isEmpty() || !e.contains("@")) {
            cb.fail("اكتب إيميل صحيح");
            return;
        }
        if (p.length() < 6) {
            cb.fail("الباسورد لازم ٦ حروف أو أكتر");
            return;
        }
        try {
            auth().signInWithEmailAndPassword(e, p)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) cb.ok(auth().getCurrentUser());
                        else cb.fail(message(task.getException()));
                    });
        } catch (Throwable t) {
            cb.fail(message(t));
        }
    }

    public static void signUp(String email, String password, Callback cb) {
        String e = email == null ? "" : email.trim();
        String p = password == null ? "" : password;
        if (e.isEmpty() || !e.contains("@")) {
            cb.fail("اكتب إيميل صحيح");
            return;
        }
        if (p.length() < 6) {
            cb.fail("الباسورد لازم ٦ حروف أو أكتر");
            return;
        }
        try {
            auth().createUserWithEmailAndPassword(e, p)
                    .addOnCompleteListener(task -> {
                        if (!task.isSuccessful()) {
                            cb.fail(message(task.getException()));
                            return;
                        }
                        FirebaseUser u = auth().getCurrentUser();
                        if (u != null) {
                            try {
                                u.sendEmailVerification();
                            } catch (Throwable ignored) {
                            }
                        }
                        cb.ok(u);
                    });
        } catch (Throwable t) {
            cb.fail(message(t));
        }
    }

    public static void resetPassword(String email, Callback cb) {
        String e = email == null ? "" : email.trim();
        if (e.isEmpty() || !e.contains("@")) {
            cb.fail("اكتب إيميل صحيح");
            return;
        }
        try {
            auth().sendPasswordResetEmail(e)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) cb.ok(null);
                        else cb.fail(message(task.getException()));
                    });
        } catch (Throwable t) {
            cb.fail(message(t));
        }
    }

    public static void signOut() {
        try {
            auth().signOut();
        } catch (Throwable ignored) {
        }
    }

    /** دخول جوجل بـCredential Manager (زي مصروفي). */
    public static void signInWithGoogle(Activity activity, Callback cb) {
        String clientId = BuildConfig.GOOGLE_CLIENT_ID == null ? "" : BuildConfig.GOOGLE_CLIENT_ID.trim();
        if (clientId.isEmpty()) {
            cb.fail("دخول جوجل مش متظبّط في النسخة دي");
            return;
        }
        try {
            GetGoogleIdOption option = new GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setAutoSelectEnabled(false)
                    .setServerClientId(clientId)
                    .build();
            GetCredentialRequest request = new GetCredentialRequest.Builder()
                    .addCredentialOption(option)
                    .build();
            Executor executor = command -> activity.runOnUiThread(command);
            CredentialManager.create(activity).getCredentialAsync(
                    activity, request, new CancellationSignal(), executor,
                    new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                        @Override
                        public void onResult(GetCredentialResponse response) {
                            try {
                                GoogleIdTokenCredential google = GoogleIdTokenCredential
                                        .createFrom(response.getCredential().getData());
                                AuthCredential credential = GoogleAuthProvider.getCredential(google.getIdToken(), null);
                                auth().signInWithCredential(credential)
                                        .addOnCompleteListener(task -> {
                                            if (task.isSuccessful()) cb.ok(auth().getCurrentUser());
                                            else cb.fail(message(task.getException()));
                                        });
                            } catch (Throwable t) {
                                cb.fail("مقدرتش أكمّل دخول جوجل. جرّب تاني.");
                            }
                        }

                        @Override
                        public void onError(@NonNull GetCredentialException e) {
                            if (e instanceof NoCredentialException) {
                                cb.fail("مفيش حساب جوجل على التليفون ده. سجّل بالإيميل والباسورد.");
                            } else {
                                cb.fail("دخول جوجل مشتغلش. جرّب تاني أو استخدم الإيميل.");
                            }
                        }
                    });
        } catch (Throwable t) {
            cb.fail("دخول جوجل مش متاح على الجهاز ده");
        }
    }

    /** رسائل عربية مفهومة بدل أكواد Firebase. */
    public static String message(Throwable t) {
        if (t == null) return "حصلت مشكلة. جرّب تاني.";
        if (t instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) t).getErrorCode();
            if (code == null) code = "";
            switch (code) {
                case "ERROR_INVALID_EMAIL":
                    return "الإيميل مش صح";
                case "ERROR_WRONG_PASSWORD":
                case "ERROR_INVALID_CREDENTIAL":
                    return "الباسورد غلط";
                case "ERROR_USER_NOT_FOUND":
                    return "مفيش حساب بالإيميل ده. اعمل حساب جديد.";
                case "ERROR_EMAIL_ALREADY_IN_USE":
                    return "الإيميل ده متسجل قبل كده. سجّل دخول بدل ما تعمل حساب.";
                case "ERROR_WEAK_PASSWORD":
                    return "الباسورد ضعيف، خليه ٦ حروف أو أكتر";
                case "ERROR_TOO_MANY_REQUESTS":
                    return "محاولات كتير. استنى شوية وجرّب تاني.";
                case "ERROR_NETWORK_REQUEST_FAILED":
                    return "مفيش نت. جرّب لما النت يرجع.";
                case "ERROR_USER_DISABLED":
                    return "الحساب ده متوقف";
                case "ERROR_OPERATION_NOT_ALLOWED":
                    return "الدخول بالإيميل مش مفعّل في المشروع";
                default:
                    return "حصلت مشكلة في الحساب (" + code + ")";
            }
        }
        String m = t.getMessage();
        if (m != null && m.contains("network")) return "مفيش نت. جرّب لما النت يرجع.";
        return "حصلت مشكلة. جرّب تاني.";
    }

    public static String message(Context context, Throwable t) {
        return message(t);
    }
}
