package com.example.py_damb2026ii.model;

/**
 * RptaAuth
 * Objeto DTO de respuesta (Response) devuelto por el servidor tras autenticar credenciales en /auth.
 * Contiene el token JWT firmado, el rol del usuario y los datos de perfil/sucursal.
 */
public class RptaAuth {
    private String access_token; // Token de autenticación JWT
    private UserInfo user; // Objeto con información detallada del usuario
    private String rol; // Nombre del rol
    private String role; // Nombre de rol secundario/fallback

    /** Información del usuario devuelta en la respuesta de autenticación. */
    public static class UserInfo {
        private int id;
        private String username;
        private String nombre;
        private String correo;
        private String rol;
        private int id_sucursal;
        private String sucursal;

        public String getRol() { return rol; }
        public int getIdSucursal() { return id_sucursal; }
        public String getSucursal() { return sucursal; }
        public int getId() { return id; }
    }

    public String getAccess_token() { return access_token; }
    public UserInfo getUser() { return user; }

    /** Retorna el rol del usuario priorizando la estructura devuelta. */
    public String getRol() {
        if (user != null && user.getRol() != null && !user.getRol().isEmpty()) return user.getRol();
        if (rol != null && !rol.isEmpty()) return rol;
        return role == null || role.isEmpty() ? "Solicitante" : role;
    }

    /** Retorna el nombre visible del usuario para mostrar en la interfaz. */
    public String getNombreVisible(String ingreso) {
        if (user != null) {
            if (user.nombre != null && !user.nombre.trim().isEmpty()) return user.nombre.trim();
            if (user.username != null && !user.username.trim().isEmpty()) return user.username.trim();
        }
        return ingreso == null ? "Colaborador" : ingreso;
    }
}
