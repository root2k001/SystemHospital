package dao;

import configuraciones.PasswordHasher;
import configuraciones.SqlServerConexion;
import models.Usuario;

import java.math.BigDecimal;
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

        String sql = "INSERT INTO Usuarios(nombre, apellido, correo, contrasena, DNI, FechaNacimiento, genero, rol) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, N'titular')";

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
                + "Altura, peso, Tipo_de_Sangre, foto_perfil, rol, doctor_id FROM Usuarios WHERE correo = ?";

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
                u.setRol(rs.getString("rol"));
                int doctorId = rs.getInt("doctor_id");
                u.setDoctorId(rs.wasNull() ? null : doctorId);
                u.setContrasena(null);
                return u;
            }
        }
    }

    public boolean existeUsuario(String dni, String correo) throws SQLException {
        return existeDni(dni) || existeCorreo(correo);
    }

    public boolean existeDni(String dni) throws SQLException {
        return existePorCampo("DNI", dni);
    }

    public boolean existeCorreo(String correo) throws SQLException {
        return existePorCampo("correo", correo);
    }

    private boolean existePorCampo(String campo, String valor) throws SQLException {
        String sql = "SELECT COUNT(*) FROM Usuarios WHERE " + campo + " = ?";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, valor);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        }
        return false;
    }

    public boolean actualizarPerfil(int idUsuario, String altura, String peso, String tipoSangre, String correo)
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

    public boolean existeOtroUsuarioConCorreo(int idUsuario, String correo) throws SQLException {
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

    public Usuario obtenerPorId(int idUsuario) throws SQLException {
        String query = "SELECT ID, nombre, apellido, correo, DNI, FechaNacimiento, genero, "
                + "Altura, peso, Tipo_de_Sangre, foto_perfil, rol, doctor_id FROM Usuarios WHERE ID = ?";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(query)) {
            ps.setInt(1, idUsuario);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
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
                u.setRol(rs.getString("rol"));
                int doctorId = rs.getInt("doctor_id");
                u.setDoctorId(rs.wasNull() ? null : doctorId);
                return u;
            }
        }
    }

    public boolean actualizarDatosClinicos(int idUsuario, String altura, String peso, String tipoSangre)
            throws SQLException {
        String sql = "UPDATE Usuarios SET Altura = ?, peso = ?, Tipo_de_sangre = ? WHERE ID = ?";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            setNullableDecimal(ps, 1, altura);
            setNullableDecimal(ps, 2, peso);
            ps.setString(3, tipoSangre);
            ps.setInt(4, idUsuario);
            return ps.executeUpdate() > 0;
        }
    }

    /**
     * Updates only the clinical columns whose flags are true. Other columns stay as stored,
     * so a concurrent writer of a different field is not overwritten.
     */
    public boolean actualizarDatosClinicosParcial(int idUsuario,
                                                 boolean actualizarPeso, String peso,
                                                 boolean actualizarAltura, String altura,
                                                 boolean actualizarSangre, String tipoSangre)
            throws SQLException {
        if (!actualizarPeso && !actualizarAltura && !actualizarSangre) {
            return obtenerPorId(idUsuario) != null;
        }
        String sql = "UPDATE Usuarios SET "
                + "peso = CASE WHEN ? = 1 THEN ? ELSE peso END, "
                + "Altura = CASE WHEN ? = 1 THEN ? ELSE Altura END, "
                + "Tipo_de_sangre = CASE WHEN ? = 1 THEN ? ELSE Tipo_de_sangre END "
                + "WHERE ID = ?";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            bindPartialDecimal(ps, 1, 2, actualizarPeso, peso);
            bindPartialDecimal(ps, 3, 4, actualizarAltura, altura);
            ps.setInt(5, actualizarSangre ? 1 : 0);
            if (!actualizarSangre || tipoSangre == null || tipoSangre.isBlank()) {
                ps.setObject(6, null);
            } else {
                ps.setString(6, tipoSangre);
            }
            ps.setInt(7, idUsuario);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean actualizarPerfilParcial(int idUsuario, String correo,
                                          boolean actualizarPeso, String peso,
                                          boolean actualizarAltura, String altura,
                                          boolean actualizarSangre, String tipoSangre)
            throws SQLException {
        String sql = "UPDATE Usuarios SET correo = ?, "
                + "peso = CASE WHEN ? = 1 THEN ? ELSE peso END, "
                + "Altura = CASE WHEN ? = 1 THEN ? ELSE Altura END, "
                + "Tipo_de_sangre = CASE WHEN ? = 1 THEN ? ELSE Tipo_de_sangre END "
                + "WHERE ID = ?";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, correo);
            bindPartialDecimal(ps, 2, 3, actualizarPeso, peso);
            bindPartialDecimal(ps, 4, 5, actualizarAltura, altura);
            ps.setInt(6, actualizarSangre ? 1 : 0);
            if (!actualizarSangre || tipoSangre == null || tipoSangre.isBlank()) {
                ps.setObject(7, null);
            } else {
                ps.setString(7, tipoSangre);
            }
            ps.setInt(8, idUsuario);
            return ps.executeUpdate() > 0;
        }
    }

    private static void bindPartialDecimal(PreparedStatement ps, int flagIndex, int valueIndex,
                                           boolean actualizar, String value) throws SQLException {
        ps.setInt(flagIndex, actualizar ? 1 : 0);
        if (!actualizar) {
            ps.setObject(valueIndex, null);
            return;
        }
        setNullableDecimal(ps, valueIndex, value);
    }

    public boolean actualizarFoto(int idUsuario, String fotoBase64) throws SQLException {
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
        ps.setBigDecimal(index, new BigDecimal(value.trim()));
    }
}
