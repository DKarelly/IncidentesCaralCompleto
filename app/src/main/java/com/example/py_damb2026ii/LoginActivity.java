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

import com.example.py_damb2026ii.Interface.JCPyAnyApi;
import com.example.py_damb2026ii.databinding.ActivityLoginBinding;
import com.example.py_damb2026ii.model.RequAuth;
import com.example.py_damb2026ii.model.RptaAuth;
import com.example.py_damb2026ii.model.RptaInsertarIncidente;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import android.graphics.Color;

/**
 * LoginActivity
 * Pantalla de autenticación de usuarios contra la API Flask con JWT.
 * Administra la validación de credenciales, persistencia de sesión en SharedPreferences,
 * registro del token FCM de notificaciones push y desencadenante de sincronización offline.
 */
public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Verificación de sesión activa mediante TOKEN_JWT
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
            Snackbar.make(binding.getRoot(),
                    "La recuperación de contraseña estará disponible próximamente.",
                    Snackbar.LENGTH_LONG).show();
        });

        // Evento de inicio de sesión con llamada HTTP /auth
        binding.nextButton.setOnClickListener(v -> ejecutarAutenticacion());
    }

    /** Envía credenciales al backend mediante Retrofit y guarda los datos de sesión devueltos. */
    private void ejecutarAutenticacion() {
        String usuario = binding.usernameEditText.getText() == null ? ""
                : binding.usernameEditText.getText().toString().trim();
        String clave = binding.passwordEditText.getText() == null ? ""
                : binding.passwordEditText.getText().toString();

        if (usuario.isEmpty() || clave.isEmpty()) {
            binding.txtRptaJson.setText("Ingresa usuario y contraseña");
            return;
        }

        binding.nextButton.setEnabled(false);
        binding.nextButton.setText("Ingresando...");
        binding.txtRptaJson.setText("");

        RequAuth req = new RequAuth();
        req.setUsername(usuario);
        req.setPassword(clave);

        JCPyAnyApi api = new Retrofit.Builder()
                .baseUrl(getString(R.string.dominioWS))
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(JCPyAnyApi.class);

        api.auth(req).enqueue(new Callback<RptaAuth>() {
            @Override
            public void onResponse(@NonNull Call<RptaAuth> call, @NonNull Response<RptaAuth> response) {
                binding.nextButton.setEnabled(true);
                binding.nextButton.setText("Ingresar");

                if (response.code() == 401) {
                    mostrarError("Correo o contraseña incorrectos. Inténtalo nuevamente.");
                    return;
                }

                if (!response.isSuccessful() || response.body() == null) {
                    mostrarError("No se pudo iniciar sesión. Verifica tus datos.");
                    return;
                }

                RptaAuth r = response.body();
                if (r.getAccess_token() == null || r.getAccess_token().isEmpty()) {
                    mostrarError("No se pudo validar tu sesión. Inténtalo nuevamente.");
                    return;
                }

                // Guardar datos clave en SharedPreferences "USAT_SP"
                SharedPreferences.Editor editor = prefs.edit()
                        .putString("TOKEN_JWT", r.getAccess_token())
                        .putString("USER_ROLE", r.getRol())
                        .putString("USER_NAME", r.getNombreVisible(usuario));

                if (r.getUser() != null) {
                    editor.putInt("USER_ID", r.getUser().getId());
                    editor.putInt("USER_ID_SUCURSAL", r.getUser().getIdSucursal());
                    if (r.getUser().getSucursal() != null) {
                        editor.putString("USER_SUCURSAL_NOMBRE", r.getUser().getSucursal());
                    }
                }
                editor.apply();

                final String jwtToken = r.getAccess_token();
                final String userCacheId = r.getNombreVisible(usuario);

                // Sincronizar solicitudes pendientes registradas offline
                com.example.py_damb2026ii.repository.IncidentRepository.getInstance().sincronizarPendientes(
                        LoginActivity.this, jwtToken, userCacheId, (syncedCount, extraMsg) -> {}
                );

                // Registrar token FCM para notificaciones push
                FirebaseMessaging.getInstance().getToken()
                        .addOnSuccessListener(token -> {
                            if (token != null && !token.isEmpty()) {
                                prefs.edit().putString("FCM_TOKEN", token).apply();
                                registrarFcmTokenServidor(jwtToken, token);
                            }
                        });

                Intent intent = new Intent(LoginActivity.this, MainActivity.class);
                startActivity(intent);
                finish();
            }

            @Override
            public void onFailure(@NonNull Call<RptaAuth> call, @NonNull Throwable t) {
                binding.nextButton.setEnabled(true);
                binding.nextButton.setText("Ingresar");
                mostrarError("No se pudo conectar. Comprueba tu conexión a Internet.");
            }
        });
    }

    /** Formatea el título "IncidentApp" aplicando colores estilizados. */
    private void configurarTitulo() {
        SpannableString titulo = new SpannableString("IncidentApp");
        int colorIncident = ContextCompat.getColor(this, R.color.textPrimary);
        int colorApp = ContextCompat.getColor(this, R.color.colorAccent);

        titulo.setSpan(new ForegroundColorSpan(colorIncident), 0, 8, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        titulo.setSpan(new ForegroundColorSpan(colorApp), 8, 11, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        binding.loginTitle.setText(titulo);
    }

    /** Envía el token FCM del dispositivo al servidor backend. */
    private void registrarFcmTokenServidor(String jwtToken, String fcmToken) {
        JCPyAnyApi api = new Retrofit.Builder()
                .baseUrl(getString(R.string.dominioWS))
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(JCPyAnyApi.class);

        Map<String, String> body = new HashMap<>();
        body.put("fcm_token", fcmToken);

        api.registrarFcmToken("JWT " + jwtToken, body).enqueue(new Callback<RptaInsertarIncidente>() {
            @Override
            public void onResponse(@NonNull Call<RptaInsertarIncidente> call, @NonNull Response<RptaInsertarIncidente> response) {}
            @Override
            public void onFailure(@NonNull Call<RptaInsertarIncidente> call, @NonNull Throwable t) {}
        });
    }

    /** Muestra mensajes de error en la pantalla mediante Snackbar estilizado. */
    private void mostrarError(String mensaje) {
        binding.txtRptaJson.setText(mensaje);
        Snackbar snackbar = Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_LONG);
        snackbar.setBackgroundTint(Color.parseColor("#243743"));
        snackbar.setTextColor(Color.WHITE);
        snackbar.show();
    }
}
