package dao;

import configuraciones.AppLog;
import configuraciones.PasswordHasher;
import configuraciones.SqlServerConexion;
import models.Usuario;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class UsuariosDao {

    public Usuario registrarUsuario(Usuario usuario) throws SQLException {
        if (existeUsuario(usuario.getDni(), usuario.getCorreo())) {
            return null;
        }

        String sql = "INSERT INTO Usuarios(nombre, apellido, correo, contrasena, DNI, FechaNacimiento, genero) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, usuario.getNombre());
            ps.setString(2, usuario.getApellido());
            ps.setString(3, usuario.getCorreo());
            ps.setString(4, PasswordHasher.hash(usuario.getContrasena()));
            ps.setString(5, usuario.getDni());
            ps.setString(6, usuario.getFechNac());
            ps.setString(7, usuario.getSexo());

            int filasAfectadas = ps.executeUpdate();
            if (filasAfectadas > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        usuario.setId(rs.getInt(1));
                    }
                }
                usuario.setContrasena(null);
                return usuario;
            }
        }

        return null;
    }

    public Usuario autenticar(String correo, String contrasena) throws SQLException {
        String query = "SELECT ID, nombre, apellido, correo, contrasena, DNI, FechaNacimiento, genero, "
                + "Altura, peso, Tipo_de_Sangre, foto_perfil FROM Usuarios WHERE correo = ?";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(query)) {

            ps.setString(1, correo);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }

                String storedHash = rs.getString("contrasena");
                if (!PasswordHasher.verify(contrasena, storedHash)) {
                    return null;
                }

                Usuario u = new Usuario();
                u.setId(rs.getInt("ID"));
                u.setNombre(rs.getString("nombre"));
                u.setApellido(rs.getString("apellido"));
                u.setCorreo(rs.getString("correo"));
                u.setDni(rs.getString("DNI"));
                u.setFechNac(rs.getString("FechaNacimiento"));
                u.setSexo(rs.getString("genero"));
                u.setAltura(rs.getObject("Altura") != null ? String.valueOf(rs.getDouble("Altura")) : null);
                u.setPeso(rs.getObject("peso") != null ? String.valueOf(rs.getDouble("peso")) : null);
                u.setTipoDeSangre(rs.getString("Tipo_de_Sangre"));
                u.setFotoPerfil(rs.getString("foto_perfil"));
                u.setContrasena(null);
                return u;
            }
        }
    }

    public boolean existeUsuario(String dni, String correo) throws SQLException {
        String sql = "SELECT COUNT(*) FROM Usuarios WHERE DNI = ? OR Correo = ?";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, dni);
            ps.setString(2, correo);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        }
        return false;
    }

    public static boolean actualizarPerfil(int idUsuario, String altura, String peso, String tipoSangre, String correo)
            throws SQLException {
        String sql = "UPDATE Usuarios SET Altura = ?, peso = ?, Tipo_de_sangre = ?, correo = ? WHERE ID = ?";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {

            setNullableDecimal(ps, 1, altura);
            setNullableDecimal(ps, 2, peso);
            ps.setString(3, tipoSangre);
            ps.setString(4, correo);
            ps.setInt(5, idUsuario);

            return ps.executeUpdate() > 0;
        }
    }

    public static boolean existeOtroUsuarioConCorreo(int idUsuario, String correo) throws SQLException {
        String sql = "SELECT COUNT(*) FROM Usuarios WHERE Correo = ? AND ID != ?";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, correo);
            ps.setInt(2, idUsuario);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        }
        return false;
    }

    public static boolean actualizarFoto(int idUsuario, String fotoBase64) throws SQLException {
        String sql = "UPDATE Usuarios SET foto_perfil = ? WHERE ID = ?";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, fotoBase64);
            ps.setInt(2, idUsuario);
            return ps.executeUpdate() > 0;
        }
    }

    private static void setNullableDecimal(PreparedStatement ps, int index, String value) throws SQLException {
        if (value == null || value.isBlank()) {
            ps.setObject(index, null);
            return;
        }
        try {
            ps.setBigDecimal(index, new java.math.BigDecimal(value.trim()));
        } catch (NumberFormatException e) {
            AppLog.warn(UsuariosDao.class, "Valor numérico de perfil inválido.");
            ps.setObject(index, null);
        }
    }
}
