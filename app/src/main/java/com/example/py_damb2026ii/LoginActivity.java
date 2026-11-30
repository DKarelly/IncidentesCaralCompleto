package com.example.py_damb2026ii;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.py_damb2026ii.databinding.ActivityLoginBinding;
import com.example.py_damb2026ii.repository.SupabaseAuthRepository;
import com.example.py_damb2026ii.repository.AuthCallback;
import com.example.py_damb2026ii.repository.MobileUser;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.messaging.FirebaseMessaging;
import android.graphics.Color;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences checkPrefs = getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        String tokenPersistente = checkPrefs.getString("TOKEN_JWT", "");
        if (!tokenPersistente.isEmpty()) {
            Intent intent = new Intent(LoginActivity.this, MainActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        getWindow().setStatusBarColor(getColor(R.color.screenBackgroundColor));
        getWindow().setNavigationBarColor(getColor(R.color.screenBackgroundColor));
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        );

        prefs = getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        configurarTitulo();

        binding.txtForgot.setOnClickListener(v -> {
            Snackbar.make(
                    binding.getRoot(),
                    "La recuperación de contraseña estará disponible próximamente.",
                    Snackbar.LENGTH_LONG
            ).show();
        });

        binding.nextButton.setOnClickListener(v -> {
            String usuario = binding.usernameEditText.getText() == null
                    ? ""
                    : binding.usernameEditText.getText().toString().trim();

            String clave = binding.passwordEditText.getText() == null
                    ? ""
                    : binding.passwordEditText.getText().toString();

            if (usuario.isEmpty() || clave.isEmpty()) {
                binding.txtRptaJson.setText("Ingresa usuario y contraseña");
                return;
            }

            binding.nextButton.setEnabled(false);
            binding.nextButton.setText("Ingresando...");
            binding.txtRptaJson.setText("");

            SupabaseAuthRepository.INSTANCE.login(usuario, clave, new AuthCallback() {
                @Override
                public void onSuccess(
                        @NonNull MobileUser user,
                        @NonNull java.util.List<com.example.py_damb2026ii.repository.MobileMembership> memberships,
                        @NonNull String accessToken,
                        @NonNull String refreshToken) {

                    String areasStr = "";
                    if (user.getAreasAutorizadasList() != null && !user.getAreasAutorizadasList().isEmpty()) {
                        areasStr = android.text.TextUtils.join(",", user.getAreasAutorizadasList());
                    }

                    SharedPreferences.Editor editor = prefs.edit()
                            .putString("TOKEN_JWT", accessToken)
                            .putString("REFRESH_TOKEN", refreshToken)
                            .putLong("SESSION_START", System.currentTimeMillis())
                            .putString("USER_ROLE", user.getRol())
                            .putString("USER_NAME", user.getNombre())
                            .putString("USER_CORREO", user.getCorreo())
                            .putString("USER_EMAIL", user.getCorreo())
                            .putString("USER_ID", user.getId())
                            .putString("USER_EMPRESA_ID", user.getEmpresa_id() != null ? user.getEmpresa_id() : "")
                            .putString("USER_EMPRESA_NOMBRE", user.getEmpresaNombre() != null ? user.getEmpresaNombre() : "")
                            .putString("USER_SUCURSAL_NOMBRE", user.getSucursalNombre() != null ? user.getSucursalNombre() : "")
                            .putBoolean("PUEDE_GESTIONAR_INCIDENTES", user.isPuedeGestionarIncidentes())
                            .putString("AREAS_AUTORIZADAS", areasStr);

                    if (user.getSucursal_id() != null) {
                        editor.putString("USER_SUCURSAL_ID", user.getSucursal_id());
                    }
                    editor.commit();

                    FirebaseMessaging.getInstance().getToken()
                            .addOnSuccessListener(token -> {
                                if (token != null && !token.isEmpty()) {
                                    prefs.edit().putString("FCM_TOKEN", token).apply();
                                    SupabaseAuthRepository.INSTANCE.registrarTokenPush(token);
                                }
                            });

                    Intent intent = new Intent(LoginActivity.this, MainActivity.class);
                    startActivity(intent);
                    finish();
                }

                @Override
                public void onError(@NonNull String message) {
                    binding.nextButton.setEnabled(true);
                    binding.nextButton.setText("Ingresar");
                    mostrarError(message);
                }
            }, androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(LoginActivity.this));
        });
    }

    private void configurarTitulo() {
        SpannableString titulo = new SpannableString("IncidentCaral");
        int colorIncident = ContextCompat.getColor(this, R.color.caral_green);
        int colorApp = ContextCompat.getColor(this, R.color.caral_gold);

        titulo.setSpan(new ForegroundColorSpan(colorIncident), 0, 8, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        titulo.setSpan(new ForegroundColorSpan(colorApp), 8, 13, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        binding.loginTitle.setText(titulo);
    }

    private void mostrarError(String mensaje) {
        binding.txtRptaJson.setText(mensaje);
        Snackbar snackbar = Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_LONG);
        snackbar.setBackgroundTint(ContextCompat.getColor(this, R.color.caral_text_primary));
        snackbar.setTextColor(Color.WHITE);
        snackbar.show();
    }
}
