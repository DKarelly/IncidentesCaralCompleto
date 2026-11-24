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
 * Pantalla de inicio de sesión de la aplicación.
 * Maneja la entrada de correo/usuario y contraseña, valida credenciales contra la API Flask mediante JWT,
 * guarda la sesión en SharedPreferences, registra el token FCM para notificaciones push y navega a MainActivity.
 */
public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding; // Objeto de enlace de vista (ViewBinding)
    private SharedPreferences prefs; // Preferencias locales para guardar datos de sesión

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Paso 1: Abrir el archivo de preferencias "USAT_SP"
        SharedPreferences checkPrefs = getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        // Paso 2: Leer el token JWT guardado
        String tokenPersistente = checkPrefs.getString("TOKEN_JWT", "");
        
        // Paso 3: Si ya existe un token guardado, saltar el login e ir directo a MainActivity
        if (!tokenPersistente.isEmpty()) {
            Intent intent = new Intent(LoginActivity.this, MainActivity.class);
            startActivity(intent);
            finish(); // Cerrar LoginActivity
            return;
        }

        // Configurar los colores de las barras de estado y navegación del sistema
        getWindow().setStatusBarColor(getColor(R.color.screenBackgroundColor));
        getWindow().setNavigationBarColor(getColor(R.color.screenBackgroundColor));
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        );

        // Inicializar SharedPreferences
        prefs = getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        // Inflar la vista de login mediante ViewBinding
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Configurar título "IncidentApp" con colores
        configurarTitulo();

        // Listener para opción de contraseña olvidada
        binding.txtForgot.setOnClickListener(v -> {
            Snackbar.make(binding.getRoot(),
                    "La recuperación de contraseña estará disponible próximamente.",
                    Snackbar.LENGTH_LONG).show();
        });

        // Listener del botón para procesar el inicio de sesión
        binding.nextButton.setOnClickListener(v -> ejecutarAutenticacion());
    }

    /**
     * Procesa la entrada del usuario, valida que no esté vacía y realiza la llamada a la API Flask /auth.
     */
    private void ejecutarAutenticacion() {
        // Leer texto de usuario/correo
        String usuario = binding.usernameEditText.getText() == null ? ""
                : binding.usernameEditText.getText().toString().trim();
        // Leer texto de contraseña
        String clave = binding.passwordEditText.getText() == null ? ""
                : binding.passwordEditText.getText().toString();

        // Validar que ambos campos contengan texto
        if (usuario.isEmpty() || clave.isEmpty()) {
            binding.txtRptaJson.setText("Ingresa usuario y contraseña");
            return;
        }

        // Bloquear botón e indicar estado "Ingresando..."
        binding.nextButton.setEnabled(false);
        binding.nextButton.setText("Ingresando...");
        binding.txtRptaJson.setText("");

        // Crear objeto Request con las credenciales
        RequAuth req = new RequAuth();
        req.setUsername(usuario);
        req.setPassword(clave);

        // Crear cliente Retrofit con la URL base de PythonAnywhere
        JCPyAnyApi api = new Retrofit.Builder()
                .baseUrl(getString(R.string.dominioWS))
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(JCPyAnyApi.class);

        // Ejecutar petición POST /auth de forma asíncrona
        api.auth(req).enqueue(new Callback<RptaAuth>() {
            @Override
            public void onResponse(@NonNull Call<RptaAuth> call, @NonNull Response<RptaAuth> response) {
                // Habilitar botón nuevamente
                binding.nextButton.setEnabled(true);
                binding.nextButton.setText("Ingresar");

                // Error HTTP 401: Credenciales inválidas
                if (response.code() == 401) {
                    mostrarError("Correo o contraseña incorrectos. Inténtalo nuevamente.");
                    return;
                }

                // Error HTTP distinto a éxito
                if (!response.isSuccessful() || response.body() == null) {
                    mostrarError("No se pudo iniciar sesión. Verifica tus datos.");
                    return;
                }

                // Obtener objeto respuesta RptaAuth
                RptaAuth r = response.body();
                if (r.getAccess_token() == null || r.getAccess_token().isEmpty()) {
                    mostrarError("No se pudo validar tu sesión. Inténtalo nuevamente.");
                    return;
                }

                // Guardar los datos de sesión devueltos en SharedPreferences ("USAT_SP")
                SharedPreferences.Editor editor = prefs.edit()
                        .putString("TOKEN_JWT", r.getAccess_token()) // Token de autorización JWT
                        .putString("USER_ROLE", r.getRol()) // Rol (Administrador, Técnico, Solicitante)
                        .putString("USER_NAME", r.getNombreVisible(usuario)); // Nombre del usuario

                if (r.getUser() != null) {
                    editor.putInt("USER_ID", r.getUser().getId()); // ID numérico de usuario
                    editor.putInt("USER_ID_SUCURSAL", r.getUser().getIdSucursal()); // ID de sucursal
                    if (r.getUser().getSucursal() != null) {
                        editor.putString("USER_SUCURSAL_NOMBRE", r.getUser().getSucursal()); // Nombre sucursal
                    }
                }
                editor.apply(); // Guardar cambios asíncronamente

                final String jwtToken = r.getAccess_token();
                final String userCacheId = r.getNombreVisible(usuario);

                // Activar sincronización de solicitudes pendientes creadas offline
                com.example.py_damb2026ii.repository.IncidentRepository.getInstance().sincronizarPendientes(
                        LoginActivity.this, jwtToken, userCacheId, (syncedCount, extraMsg) -> {}
                );

                // Obtener token FCM de Firebase Messaging y enviarlo al servidor
                FirebaseMessaging.getInstance().getToken()
                        .addOnSuccessListener(token -> {
                            if (token != null && !token.isEmpty()) {
                                prefs.edit().putString("FCM_TOKEN", token).apply();
                                registrarFcmTokenServidor(jwtToken, token);
                            }
                        });

                // Abrir MainActivity y cerrar LoginActivity
                Intent intent = new Intent(LoginActivity.this, MainActivity.class);
                startActivity(intent);
                finish();
            }

            @Override
            public void onFailure(@NonNull Call<RptaAuth> call, @NonNull Throwable t) {
                // Habilitar botón y mostrar mensaje de error de conexión
                binding.nextButton.setEnabled(true);
                binding.nextButton.setText("Ingresar");
                mostrarError("No se pudo conectar. Comprueba tu conexión a Internet.");
            }
        });
    }

    /** Aplica dos colores a la cadena "IncidentApp" para dar estilo al título principal. */
    private void configurarTitulo() {
        SpannableString titulo = new SpannableString("IncidentApp");
        int colorIncident = ContextCompat.getColor(this, R.color.textPrimary);
        int colorApp = ContextCompat.getColor(this, R.color.colorAccent);

        titulo.setSpan(new ForegroundColorSpan(colorIncident), 0, 8, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        titulo.setSpan(new ForegroundColorSpan(colorApp), 8, 11, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        binding.loginTitle.setText(titulo);
    }

    /** Envía el token de notificaciones FCM generado por Firebase al servidor backend. */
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

    /** Muestra mensajes de aviso o error en un Snackbar flotante estilizado. */
    private void mostrarError(String mensaje) {
        binding.txtRptaJson.setText(mensaje);
        Snackbar snackbar = Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_LONG);
        snackbar.setBackgroundTint(Color.parseColor("#243743"));
        snackbar.setTextColor(Color.WHITE);
        snackbar.show();
    }
}
