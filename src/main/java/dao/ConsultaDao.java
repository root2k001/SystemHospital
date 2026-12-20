package dao;

import configuraciones.SqlServerConexion;
import models.Consulta;
import models.Usuario;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ConsultaDao {

    public int registrarCita(Consulta consulta) throws SQLException {
        String sql = "INSERT INTO Consultas "
                + "(paciente_id, doctor_id, fecha, hora, motivo, codigo_reserva, "
                + " metodo_pago, estado, tipo_reserva) "
                + "OUTPUT INSERTED.ID "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, consulta.getPacienteId());
            ps.setInt(2, consulta.getDoctorId());
            ps.setString(3, consulta.getFecha());
            ps.setString(4, consulta.getHora());
            ps.setString(5, consulta.getMotivo());
            ps.setString(6, consulta.getCodigoReserva());
            ps.setString(7, consulta.getMetodoPago());
            ps.setString(8, consulta.getEstado());
            ps.setString(9, consulta.getTipoReserva());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        return -1;
    }

    public int obtenerOCrearPacienteTitular(Usuario usuario) throws SQLException {
        String sqlBuscar = "SELECT TOP 1 ID FROM Pacientes WHERE usuario_id = ? AND Parentesco = 'Titular'";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sqlBuscar)) {

            ps.setInt(1, usuario.getId());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }

        String sqlInsertar = "INSERT INTO Pacientes "
                + "(Parentesco, DNI, Genero, ApellidoPat, ApellidoMat, Nombre, "
                + " FechaNacimiento, Correo, Telefono, Direccion, Motivo_consulta, usuario_id) "
                + "OUTPUT INSERTED.ID "
                + "VALUES ('Titular', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sqlInsertar)) {

            ps.setString(1, usuario.getDni() != null ? usuario.getDni() : "");
            ps.setString(2, usuario.getSexo() != null ? usuario.getSexo() : "");
            ps.setString(3, usuario.getApellido() != null ? usuario.getApellido() : "");
            ps.setString(4, "");
            ps.setString(5, usuario.getNombre() != null ? usuario.getNombre() : "");
            ps.setString(6, emptyToNull(usuario.getFechNac()));
            ps.setString(7, usuario.getCorreo() != null ? usuario.getCorreo() : "");
            ps.setString(8, "");
            ps.setString(9, "");
            ps.setString(10, "Consulta Médica");
            ps.setInt(11, usuario.getId());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            if (esViolacionUnicidad(e)) {
                int existente = buscarPacientePorDni(usuario);
                if (existente > 0) {
                    return existente;
                }
            }
            throw e;
        }
        return -1;
    }

    private int buscarPacientePorDni(Usuario usuario) throws SQLException {
        String sql = "SELECT TOP 1 ID FROM Pacientes WHERE usuario_id = ? AND DNI = ?";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, usuario.getId());
            ps.setString(2, usuario.getDni() != null ? usuario.getDni() : "");
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        return -1;
    }

    private static boolean esViolacionUnicidad(SQLException e) {
        int code = e.getErrorCode();
        return code == 2601 || code == 2627;
    }

    public boolean pacientePerteneceAUsuario(int pacienteId, int usuarioId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM Pacientes WHERE ID = ? AND usuario_id = ?";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, pacienteId);
            ps.setInt(2, usuarioId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    public List<Map<String, Object>> listarPorUsuario(int usuarioId) throws SQLException {
        String sql = "SELECT c.ID, c.codigo_reserva, c.fecha, c.hora, c.motivo, "
                + "c.estado, c.metodo_pago, c.tipo_reserva, "
                + "d.nombre AS doctor_nombre, d.especialidad, "
                + "p.Nombre AS pac_nombre, p.ApellidoPat AS pac_apellido, "
                + "p.Parentesco "
                + "FROM Consultas c "
                + "LEFT JOIN Doctores d ON c.doctor_id = d.ID "
                + "LEFT JOIN Pacientes p ON c.paciente_id = p.ID "
                + "WHERE p.usuario_id = ? "
                + "ORDER BY c.fecha DESC, c.hora DESC";

        List<Map<String, Object>> lista = new ArrayList<>();

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, usuarioId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getInt("ID"));
                    row.put("codigo", rs.getString("codigo_reserva"));
                    row.put("fecha", rs.getString("fecha"));
                    row.put("hora", rs.getString("hora"));
                    row.put("motivo", rs.getString("motivo"));
                    row.put("estado", rs.getString("estado"));
                    String metodoPago = rs.getString("metodo_pago");
                    row.put("metodoPago", metodoPago);
                    row.put("estadoPago", estadoPagoDe(metodoPago));
                    row.put("tipoReserva", rs.getString("tipo_reserva"));
                    row.put("doctorNombre", rs.getString("doctor_nombre"));
                    row.put("especialidad", rs.getString("especialidad"));
                    row.put("pacNombre", rs.getString("pac_nombre"));
                    row.put("pacApellido", rs.getString("pac_apellido"));
                    row.put("parentesco", rs.getString("Parentesco"));
                    lista.add(row);
                }
            }
        }
        return lista;
    }

    public boolean cancelarCita(String codigo, int usuarioId) throws SQLException {
        String sql = "UPDATE c SET c.estado = 'Cancelada' "
                + "FROM Consultas c "
                + "INNER JOIN Pacientes p ON c.paciente_id = p.ID "
                + "WHERE c.codigo_reserva = ? AND p.usuario_id = ? AND c.estado = 'Reservada'";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, codigo);
            ps.setInt(2, usuarioId);
            return ps.executeUpdate() > 0;
        }
    }

    public static String estadoPagoDe(String metodoPago) {
        if ("inmediato".equalsIgnoreCase(metodoPago)) {
            return "Pagado (simulado)";
        }
        return "Pendiente";
    }

    private static String emptyToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value;
    }
}
