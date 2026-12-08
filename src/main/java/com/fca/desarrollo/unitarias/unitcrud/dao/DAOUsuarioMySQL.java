package com.fca.desarrollo.unitarias.unitcrud.dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import com.fca.desarrollo.unitarias.unitcrud.dao.modelo.Usuario;

public class DAOUsuarioMySQL implements IDAOUsuario {

    private Connection connection;

    public DAOUsuarioMySQL() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            connection = DriverManager.getConnection(
                    setting("db.url", "DB_URL"),
                    setting("db.user", "DB_USER"),
                    setting("db.password", "DB_PASSWORD"));
        } catch (Exception e) {
            throw new RuntimeException("Error al conectar con la base de datos MySQL", e);
        }
    }

    private static String setting(String property, String environmentVariable) {
        String value = System.getProperty(property);
        if (value == null || value.trim().isEmpty()) {
            value = System.getenv(environmentVariable);
        }
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalStateException("Configure " + property + " o " + environmentVariable);
        }
        return value;
    }

    public DAOUsuarioMySQL(Connection connection) {
        if (connection == null) {
            throw new IllegalArgumentException("La conexión no puede ser null");
        }
        this.connection = connection;
    }

    // -------------------------------------------------------
    // Método auxiliar: mapea un ResultSet a un objeto Usuario
    // -------------------------------------------------------
    private Usuario mapRow(ResultSet rs) throws SQLException {
        return new Usuario(
                rs.getString("nombre"),
                rs.getString("email"),
                rs.getString("password"),
                rs.getInt("id"));
    }

    // -------------------------------------------------------
    // findUserByEmail
    // -------------------------------------------------------
    @Override
    public Usuario findUserByEmail(String email) {
        String sql = "SELECT id, nombre, email, password FROM Usuario WHERE email = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error al buscar usuario por email: " + email, e);
        }
        return null;
    }

    // -------------------------------------------------------
    // save — inserta y retorna el id generado por MySQL
    // -------------------------------------------------------
    @Override
    public int save(Usuario u) {
        String sql = "INSERT INTO Usuario (nombre, email, password) VALUES (?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, u.getNombre());
            ps.setString(2, u.getEmail());
            ps.setString(3, u.getPassword());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error al guardar usuario: " + u.getEmail(), e);
        }
        throw new RuntimeException("No se generó id al guardar el usuario: " + u.getEmail());
    }

    // -------------------------------------------------------
    // findAll
    // -------------------------------------------------------
    @Override
    public List<Usuario> findAll() {
        String sql = "SELECT id, nombre, email, password FROM Usuario";
        List<Usuario> lista = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error al obtener todos los usuarios", e);
        }
        return lista;
    }

    // -------------------------------------------------------
    // findById
    // -------------------------------------------------------
    @Override
    public Usuario findById(int id) {
        String sql = "SELECT id, nombre, email, password FROM Usuario WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error al buscar usuario por id: " + id, e);
        }
        return null;
    }

    // -------------------------------------------------------
    // deleteById
    // -------------------------------------------------------
    @Override
    public boolean deleteById(int id) {
        String sql = "DELETE FROM Usuario WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Error al eliminar usuario con id: " + id, e);
        }
    }

    // -------------------------------------------------------
    // update — actualiza nombre y password; retorna el usuario
    // -------------------------------------------------------
    @Override
    public Usuario update(Usuario u) {
        String sql = "UPDATE Usuario SET nombre = ?, password = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, u.getNombre());
            ps.setString(2, u.getPassword());
            ps.setInt(3, u.getId());
            int filas = ps.executeUpdate();
            if (filas == 0) {
                throw new RuntimeException("No se encontró usuario con id: " + u.getId());
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error al actualizar usuario con id: " + u.getId(), e);
        }
        return findById(u.getId());
    }

    @Override
    public Usuario findUserEmail(String email) {
        return findUserByEmail(email);
    }

    @Override
    public Usuario findByUserName(String name) {
        return findUserByEmail(name);
    }

    @Override
    public boolean delateById(int id) {
        return deleteById(id);
    }
}
