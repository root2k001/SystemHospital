package dao;

import configuraciones.SqlServerConexion;
import models.Resena;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class ResenaDao {

    public boolean existePorConsulta(int consultaId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM Resenas WHERE consulta_id = ?";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, consultaId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    public Resena registrar(Resena resena) throws SQLException {
        String insert = "INSERT INTO Resenas (consulta_id, paciente_id, doctor_id, puntuacion, comentario) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (Connection con = SqlServerConexion.conectar();
             PreparedStatement ps = con.prepareStatement(insert, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, resena.getConsultaId());
            ps.setInt(2, resena.getPacienteId());
            ps.setInt(3, resena.getDoctorId());
            ps.setInt(4, resena.getPuntuacion());
            ps.setString(5, resena.getComentario());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    resena.setId(keys.getInt(1));
                }
            }
        }
        return resena;
    }
}
