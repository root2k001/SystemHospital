package dao;

import configuraciones.SqlServerConexion;
import models.Paciente;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PacienteDao {

    public boolean archivarPaciente(String dni, int usuarioId) throws SQLException {
        String sql = "UPDATE Pacientes SET activo = 0 "
                + "WHERE DNI = ? AND usuario_id = ? AND activo = 1 AND Parentesco <> N'Titular'";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, dni);
            ps.setInt(2, usuarioId);
            return ps.executeUpdate() > 0;
        }
    }

    public void agregarPaciente(Paciente paciente) throws SQLException {
        String query = "INSERT INTO Pacientes "
                + "(Parentesco, DNI, Genero, ApellidoPat, ApellidoMat, Nombre, "
                + " FechaNacimiento, Correo, Telefono, Direccion, Motivo_consulta, "
                + " usuario_id, activo) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(query)) {

            bindPaciente(ps, paciente);
            ps.setInt(12, paciente.getusuarioId());
            int filas = ps.executeUpdate();
            if (filas <= 0) {
                throw new SQLException("No se insertó el paciente.");
            }
        }
    }

    public boolean reactivarYVincular(Paciente paciente) throws SQLException {
        String query = "UPDATE Pacientes SET Parentesco = ?, Genero = ?, ApellidoPat = ?, ApellidoMat = ?, "
                + "Nombre = ?, FechaNacimiento = ?, Correo = ?, Telefono = ?, Direccion = ?, "
                + "Motivo_consulta = ?, usuario_id = ?, activo = 1 "
                + "WHERE DNI = ? AND activo = 0";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(query)) {
            ps.setString(1, paciente.getParentesco());
            ps.setString(2, paciente.getSexo());
            ps.setString(3, paciente.getApellidoPat());
            ps.setString(4, paciente.getApellidoMat());
            ps.setString(5, paciente.getNombre());
            ps.setString(6, emptyToNull(paciente.getFecha()));
            ps.setString(7, paciente.getCorreo());
            ps.setString(8, paciente.getTelefono());
            ps.setString(9, paciente.getDireccion());
            ps.setString(10, paciente.getConsulta());
            ps.setInt(11, paciente.getusuarioId());
            ps.setString(12, paciente.getDni());
            return ps.executeUpdate() > 0;
        }
    }

    public List<Map<String, Object>> obtenerTodosLosPacientes(int idUsuario) throws SQLException {
        List<Map<String, Object>> listaPacientes = new ArrayList<>();
        String sql = "SELECT ID, Nombre, FechaNacimiento, Genero, Telefono, Direccion, Motivo_consulta, "
                + "Parentesco, DNI, ApellidoPat, ApellidoMat, Correo FROM Pacientes "
                + "WHERE usuario_id = ? AND activo = 1";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement pstmt = con.prepareStatement(sql)) {
            pstmt.setInt(1, idUsuario);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> paciente = new HashMap<>();
                    paciente.put("id", rs.getString("ID"));
                    paciente.put("nombre", rs.getString("Nombre"));
                    paciente.put("fechaNac", rs.getString("FechaNacimiento"));
                    paciente.put("genero", rs.getString("Genero"));
                    paciente.put("telefono", rs.getString("Telefono"));
                    paciente.put("direccion", rs.getString("Direccion"));
                    paciente.put("motivo", rs.getString("Motivo_consulta"));
                    paciente.put("parentesco", rs.getString("Parentesco"));
                    paciente.put("DNI", rs.getString("DNI"));
                    paciente.put("dni", rs.getString("DNI"));
                    paciente.put("apellidoPat", rs.getString("ApellidoPat"));
                    paciente.put("apellidoMat", rs.getString("ApellidoMat"));
                    paciente.put("correo", rs.getString("Correo"));
                    listaPacientes.add(paciente);
                }
            }
        }
        return listaPacientes;
    }

    public boolean editarPaciente(Paciente paciente, int usuarioId) throws SQLException {
        String query = "UPDATE Pacientes SET Parentesco = ?, Correo = ?, FechaNacimiento = ?, Telefono = ?, Direccion = ? "
                + "WHERE DNI = ? AND usuario_id = ? AND activo = 1";

        try (Connection connection = SqlServerConexion.conectar();
             PreparedStatement ps = connection.prepareStatement(query)) {
            ps.setString(1, paciente.getParentesco());
            ps.setString(2, paciente.getCorreo());
            ps.setString(3, emptyToNull(paciente.getFecha()));
            ps.setString(4, paciente.getTelefono());
            ps.setString(5, paciente.getDireccion());
            ps.setString(6, paciente.getDni());
            ps.setInt(7, usuarioId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean existePaciente(String dni, int usuarioId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM Pacientes WHERE DNI = ? AND usuario_id = ? AND activo = 1";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, dni);
            ps.setInt(2, usuarioId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        }
        return false;
    }

    /**
     * True when any active patient row already uses this DNI, regardless of account.
     */
    public boolean existeDni(String dni) throws SQLException {
        String sql = "SELECT COUNT(*) FROM Pacientes WHERE DNI = ? AND activo = 1";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, dni);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    public Paciente buscarPorDni(String dni) throws SQLException {
        String sql = "SELECT ID, Parentesco, DNI, Genero, ApellidoPat, ApellidoMat, Nombre, "
                + "FechaNacimiento, Correo, Telefono, Direccion, Motivo_consulta, usuario_id, activo, "
                + "peso, altura, Tipo_de_Sangre "
                + "FROM Pacientes WHERE DNI = ?";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, dni);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return mapPaciente(rs);
            }
        }
    }

    public Paciente buscarPorDniYUsuario(String dni, int usuarioId) throws SQLException {
        String sql = "SELECT ID, Parentesco, DNI, Genero, ApellidoPat, ApellidoMat, Nombre, "
                + "FechaNacimiento, Correo, Telefono, Direccion, Motivo_consulta, usuario_id, activo, "
                + "peso, altura, Tipo_de_Sangre "
                + "FROM Pacientes WHERE DNI = ? AND usuario_id = ?";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, dni);
            ps.setInt(2, usuarioId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return mapPaciente(rs);
            }
        }
    }

    private static Paciente mapPaciente(ResultSet rs) throws SQLException {
        Paciente paciente = new Paciente();
        paciente.setId(rs.getInt("ID"));
        paciente.setParentesco(rs.getString("Parentesco"));
        paciente.setDni(rs.getString("DNI"));
        paciente.setSexo(rs.getString("Genero"));
        paciente.setApellidoPat(rs.getString("ApellidoPat"));
        paciente.setApellidoMat(rs.getString("ApellidoMat"));
        paciente.setNombre(rs.getString("Nombre"));
        paciente.setFecha(rs.getString("FechaNacimiento"));
        paciente.setCorreo(rs.getString("Correo"));
        paciente.setTelefono(rs.getString("Telefono"));
        paciente.setDireccion(rs.getString("Direccion"));
        paciente.setConsulta(rs.getString("Motivo_consulta"));
        paciente.setusuarioId(rs.getInt("usuario_id"));
        paciente.setActivo(rs.getBoolean("activo"));
        paciente.setPeso(decimalAsString(rs, "peso"));
        paciente.setAltura(decimalAsString(rs, "altura"));
        paciente.setTipoDeSangre(rs.getString("Tipo_de_Sangre"));
        return paciente;
    }

    public Paciente buscarPorId(int pacienteId) throws SQLException {
        String sql = "SELECT ID, Parentesco, DNI, Genero, ApellidoPat, ApellidoMat, Nombre, "
                + "FechaNacimiento, Correo, Telefono, Direccion, Motivo_consulta, usuario_id, activo, "
                + "peso, altura, Tipo_de_Sangre "
                + "FROM Pacientes WHERE ID = ?";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, pacienteId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return mapPaciente(rs);
            }
        }
    }

    public boolean actualizarDatosClinicos(int pacienteId, String peso, String altura, String tipoSangre)
            throws SQLException {
        String sql = "UPDATE Pacientes SET peso = ?, altura = ?, Tipo_de_Sangre = ? WHERE ID = ? AND activo = 1";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            setNullableDecimal(ps, 1, peso);
            setNullableDecimal(ps, 2, altura);
            ps.setString(3, emptyToNull(tipoSangre));
            ps.setInt(4, pacienteId);
            return ps.executeUpdate() > 0;
        }
    }

    private static String decimalAsString(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : String.valueOf(rs.getDouble(column));
    }

    private static void setNullableDecimal(PreparedStatement ps, int index, String value) throws SQLException {
        if (value == null || value.isBlank()) {
            ps.setObject(index, null);
            return;
        }
        ps.setBigDecimal(index, new java.math.BigDecimal(value.trim()));
    }

    private static void bindPaciente(PreparedStatement ps, Paciente paciente) throws SQLException {
        ps.setString(1, paciente.getParentesco());
        ps.setString(2, paciente.getDni());
        ps.setString(3, paciente.getSexo());
        ps.setString(4, paciente.getApellidoPat());
        ps.setString(5, paciente.getApellidoMat());
        ps.setString(6, paciente.getNombre());
        ps.setString(7, emptyToNull(paciente.getFecha()));
        ps.setString(8, paciente.getCorreo());
        ps.setString(9, paciente.getTelefono());
        ps.setString(10, paciente.getDireccion());
        ps.setString(11, paciente.getConsulta());
    }

    private static String emptyToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value;
    }
}
