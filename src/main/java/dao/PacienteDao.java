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

    public boolean eliminarPaciente(String dni, int usuarioId) throws SQLException {
        try (Connection con = SqlServerConexion.conectar()) {
            con.setAutoCommit(false);

            try {
                int pacienteId = -1;
                String sqlGetId = "SELECT ID FROM Pacientes WHERE DNI = ? AND usuario_id = ?";
                try (PreparedStatement psGet = con.prepareStatement(sqlGetId)) {
                    psGet.setString(1, dni);
                    psGet.setInt(2, usuarioId);
                    try (ResultSet rs = psGet.executeQuery()) {
                        if (rs.next()) {
                            pacienteId = rs.getInt("ID");
                        } else {
                            con.rollback();
                            return false;
                        }
                    }
                }

                String sqlDelConsultas = "DELETE FROM Consultas WHERE paciente_id = ?";
                try (PreparedStatement psDel = con.prepareStatement(sqlDelConsultas)) {
                    psDel.setInt(1, pacienteId);
                    psDel.executeUpdate();
                }

                String sqlDelPac = "DELETE FROM Pacientes WHERE ID = ? AND usuario_id = ?";
                try (PreparedStatement psDelPac = con.prepareStatement(sqlDelPac)) {
                    psDelPac.setInt(1, pacienteId);
                    psDelPac.setInt(2, usuarioId);
                    int filasAfectadas = psDelPac.executeUpdate();
                    con.commit();
                    return filasAfectadas > 0;
                }
            } catch (SQLException ex) {
                con.rollback();
                throw ex;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    public void agregarPaciente(Paciente paciente) throws SQLException {
        String query = "INSERT INTO Pacientes "
                + "(Parentesco, DNI, Genero, ApellidoPat, ApellidoMat, Nombre, "
                + " FechaNacimiento, Correo, Telefono, Direccion, Motivo_consulta, "
                + " usuario_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(query)) {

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
            ps.setInt(12, paciente.getusuarioId());
            int filas = ps.executeUpdate();
            if (filas <= 0) {
                throw new SQLException("No se insertó el paciente.");
            }
        }
    }

    public List<Map<String, Object>> obtenerTodosLosPacientes(int idUsuario) throws SQLException {
        List<Map<String, Object>> listaPacientes = new ArrayList<>();
        String sql = "SELECT ID, Nombre, FechaNacimiento, Genero, Telefono, Direccion, Motivo_consulta, "
                + "Parentesco, DNI, ApellidoPat, ApellidoMat, Correo FROM Pacientes WHERE usuario_id = ?";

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
                + "WHERE DNI = ? AND usuario_id = ?";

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
        String sql = "SELECT COUNT(*) FROM Pacientes WHERE DNI = ? AND usuario_id = ?";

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
     * True when any patient row already uses this DNI, regardless of account.
     */
    public boolean existeDni(String dni) throws SQLException {
        String sql = "SELECT COUNT(*) FROM Pacientes WHERE DNI = ?";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, dni);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private static String emptyToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value;
    }
}
