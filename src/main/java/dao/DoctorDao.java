package dao;

import configuraciones.SqlServerConexion;
import models.Doctor;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DoctorDao {

    public List<String> listarEspecialidades() throws SQLException {
        List<String> lista = new ArrayList<>();
        String sql = "SELECT DISTINCT especialidad FROM Doctores WHERE activo = 1 ORDER BY especialidad";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                lista.add(rs.getString("especialidad"));
            }
        }
        return lista;
    }

    public List<Map<String, Object>> listarDoctoresPorEspecialidad(String especialidad)
            throws SQLException {

        List<Map<String, Object>> lista = new ArrayList<>();
        String sql = "SELECT ID, nombre, especialidad, bio, rating, precio, avatar_emoji, duracion_min "
                + "FROM Doctores WHERE especialidad = ? AND activo = 1";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, especialidad);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> doc = new HashMap<>();
                    doc.put("id", rs.getInt("ID"));
                    doc.put("nombre", rs.getString("nombre"));
                    doc.put("especialidad", rs.getString("especialidad"));
                    doc.put("bio", rs.getString("bio"));
                    doc.put("rating", rs.getDouble("rating"));
                    doc.put("precio", rs.getDouble("precio"));
                    doc.put("avatarEmoji", rs.getString("avatar_emoji"));
                    doc.put("duracion", rs.getInt("duracion_min"));
                    lista.add(doc);
                }
            }
        }
        return lista;
    }

    public Map<String, List<String>> listarHorariosPorDoctor(int doctorId)
            throws SQLException {

        Map<String, List<String>> horarios = new LinkedHashMap<>();
        String sql = "SELECT dia_semana, hora_inicio FROM Horarios "
                + "WHERE doctor_id = ? AND activo = 1 "
                + "ORDER BY dia_semana, hora_inicio";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, doctorId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String dia = rs.getString("dia_semana");
                    String hora = rs.getString("hora_inicio");

                    if (!horarios.containsKey(dia)) {
                        horarios.put(dia, new ArrayList<>());
                    }
                    horarios.get(dia).add(hora);
                }
            }
        }
        return horarios;
    }

    public boolean estaOcupado(int doctorId, String fecha, String hora)
            throws SQLException {

        String sql = "SELECT COUNT(*) FROM Consultas "
                + "WHERE doctor_id = ? AND fecha = ? AND hora = ? AND estado <> 'Cancelada'";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, doctorId);
            ps.setString(2, fecha);
            ps.setString(3, hora);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        }
        return false;
    }

    public Doctor obtenerActivoPorId(int doctorId) throws SQLException {
        String sql = "SELECT ID, nombre, especialidad, CML, celular, correo, imagen, activo, "
                + "bio, rating, precio, avatar_emoji, duracion_min "
                + "FROM Doctores WHERE ID = ? AND activo = 1";

        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, doctorId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Doctor doctor = new Doctor();
                doctor.setId(rs.getInt("ID"));
                doctor.setNombre(rs.getString("nombre"));
                doctor.setEspecialidad(rs.getString("especialidad"));
                doctor.setCML(rs.getString("CML"));
                doctor.setCelular(rs.getString("celular"));
                doctor.setCorreo(rs.getString("correo"));
                doctor.setImagen(rs.getString("imagen"));
                doctor.setActivo(rs.getBoolean("activo"));
                doctor.setBio(rs.getString("bio"));
                doctor.setRating(rs.getDouble("rating"));
                BigDecimal precio = rs.getBigDecimal("precio");
                doctor.setPrecio(precio != null ? precio.doubleValue() : 0);
                doctor.setAvatarEmoji(rs.getString("avatar_emoji"));
                doctor.setDuracionMin(rs.getInt("duracion_min"));
                return doctor;
            }
        }
    }

    public BigDecimal obtenerPrecioActivo(int doctorId) throws SQLException {
        String sql = "SELECT precio FROM Doctores WHERE ID = ? AND activo = 1";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, doctorId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getBigDecimal("precio");
                }
            }
        }
        return null;
    }

    public boolean horarioActivoExiste(int doctorId, String diaSemana, String horaInicio)
            throws SQLException {
        String sql = "SELECT COUNT(*) FROM Horarios h "
                + "INNER JOIN Doctores d ON d.ID = h.doctor_id "
                + "WHERE h.doctor_id = ? AND h.dia_semana = ? AND h.hora_inicio = ? "
                + "AND h.activo = 1 AND d.activo = 1";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, doctorId);
            ps.setString(2, diaSemana);
            ps.setString(3, horaInicio);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    public void recalcularRating(int doctorId) throws SQLException {
        String sql = "UPDATE Doctores SET rating = ("
                + "SELECT ROUND(AVG(CAST(puntuacion AS DECIMAL(5,2))), 2) "
                + "FROM Resenas WHERE doctor_id = ?"
                + ") WHERE ID = ?";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, doctorId);
            ps.setInt(2, doctorId);
            ps.executeUpdate();
        }
    }

    public List<String> listarHorasOcupadas(int doctorId, String fecha) throws SQLException {
        List<String> horas = new ArrayList<>();
        String sql = "SELECT hora FROM Consultas "
                + "WHERE doctor_id = ? AND fecha = ? AND estado <> 'Cancelada' "
                + "ORDER BY hora";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, doctorId);
            ps.setString(2, fecha);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    horas.add(rs.getString("hora"));
                }
            }
        }
        return horas;
    }
}
