package com.fca.desarrollo.unitarias;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import org.dbunit.DatabaseTestCase;
import org.dbunit.database.DatabaseConnection;
import org.dbunit.database.IDatabaseConnection;
import org.dbunit.dataset.IDataSet;
import org.dbunit.dataset.ITable;
import org.dbunit.dataset.xml.FlatXmlDataSetBuilder;

import com.fca.desarrollo.unitarias.unitcrud.dao.IDAOUsuario;
import com.fca.desarrollo.unitarias.unitcrud.dao.modelo.Usuario;
import com.fca.desarrollo.unitarias.unitcrud.servicio.UsuarioServicio;

public class UsuarioServicioIT extends DatabaseTestCase {

    private Connection jdbcConnection;
    private UsuarioServicio servicio;

    @Override
    protected IDatabaseConnection getConnection() throws Exception {
        return new DatabaseConnection(openConnection());
    }

    @Override
    protected IDataSet getDataSet() throws Exception {
        try (InputStream dataset = getClass().getResourceAsStream("/dataset.xml")) {
            if (dataset == null) {
                throw new IOException("No se encontró dataset.xml en el classpath");
            }
            return new FlatXmlDataSetBuilder().build(dataset);
        }
    }

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        jdbcConnection = openConnection();
        servicio = new UsuarioServicio(new JdbcUsuarioDao(jdbcConnection));
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            if (jdbcConnection != null) {
                jdbcConnection.close();
            }
        } finally {
            super.tearDown();
        }
    }

    public void testCrearUsuarioConDatosValidosPersisteEnBaseDeDatos() throws Exception {
        Usuario creado = servicio.createUser("Ana Pérez", "ana@correo.com", "password123");

        assertNotNull(creado);
        assertTrue(creado.getId() > 0);
        ITable usuarios = queryTable("SELECT id, nombre, email, password FROM Usuario WHERE id = "
                + creado.getId());
        assertEquals(1, usuarios.getRowCount());
        assertEquals("Ana Pérez", usuarios.getValue(0, "nombre"));
        assertEquals("ana@correo.com", usuarios.getValue(0, "email"));
    }

    public void testActualizarUsuarioExistentePersisteLosCambios() throws Exception {
        Usuario actualizado = servicio.updateUser(
                new Usuario("Nombre actualizado", "inicial@correo.com", "newpass123", 1));

        assertEquals("Nombre actualizado", actualizado.getNombre());
        assertEquals("newpass123", actualizado.getPassword());
        ITable usuarios = queryTable("SELECT id, nombre, email, password FROM Usuario WHERE id = 1");
        assertEquals(1, usuarios.getRowCount());
        assertEquals("Nombre actualizado", usuarios.getValue(0, "nombre"));
        assertEquals("newpass123", usuarios.getValue(0, "password"));
    }

    public void testCrearUsuarioConEmailInvalidoNoPersiste() throws Exception {
        Usuario resultado = servicio.createUser("Usuario inválido", "email-invalido", "password123");

        assertNull(resultado);
        assertEquals(1, queryTable("SELECT id FROM Usuario").getRowCount());
    }

    public void testActualizarUsuarioInexistenteLanzaExcepcion() throws Exception {
        try {
            servicio.updateUser(new Usuario("No existe", "noexiste@correo.com", "password123", 999));
            fail("Se esperaba IllegalArgumentException para un usuario inexistente");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("999"));
        }
        assertEquals(1, queryTable("SELECT id FROM Usuario").getRowCount());
    }

    private Connection openConnection() throws Exception {
        String url = setting("db.url", "DB_URL");
        String user = setting("db.user", "DB_USER");
        String password = setting("db.password", "DB_PASSWORD");
        Class.forName("com.mysql.cj.jdbc.Driver");
        return DriverManager.getConnection(url, user, password);
    }

    private String setting(String property, String environmentVariable) {
        String value = System.getProperty(property);
        if (value == null || value.trim().isEmpty()) {
            value = System.getenv(environmentVariable);
        }
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalStateException("Configure " + property + " o " + environmentVariable
                    + " para ejecutar las pruebas de integración");
        }
        return value;
    }

    private ITable queryTable(String sql) throws Exception {
        return new DatabaseConnection(jdbcConnection).createQueryTable("Usuario", sql);
    }

    private static final class JdbcUsuarioDao implements IDAOUsuario {

        private final Connection connection;

        private JdbcUsuarioDao(Connection connection) {
            this.connection = connection;
        }

        @Override
        public Usuario findUserByEmail(String email) {
            return findOne("SELECT id, nombre, email, password FROM Usuario WHERE email = ?", email);
        }

        @Override
        public Usuario findUserEmail(String email) {
            return findUserByEmail(email);
        }

        @Override
        public Usuario findByUserName(String name) {
            return findOne("SELECT id, nombre, email, password FROM Usuario WHERE nombre = ?", name);
        }

        @Override
        public int save(Usuario usuario) {
            String sql = "INSERT INTO Usuario (nombre, email, password) VALUES (?, ?, ?)";
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, usuario.getNombre());
                statement.setString(2, usuario.getEmail());
                statement.setString(3, usuario.getPassword());
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (keys.next()) {
                        return keys.getInt(1);
                    }
                    throw new IllegalStateException("La base de datos no generó un id para el usuario");
                }
            } catch (SQLException e) {
                throw new IllegalStateException("No se pudo guardar el usuario", e);
            }
        }

        @Override
        public List<Usuario> findAll() {
            List<Usuario> usuarios = new ArrayList<>();
            String sql = "SELECT id, nombre, email, password FROM Usuario";
            try (Statement statement = connection.createStatement();
                    ResultSet resultSet = statement.executeQuery(sql)) {
                while (resultSet.next()) {
                    usuarios.add(map(resultSet));
                }
                return usuarios;
            } catch (SQLException e) {
                throw new IllegalStateException("No se pudieron consultar los usuarios", e);
            }
        }

        @Override
        public Usuario findById(int id) {
            return findOne("SELECT id, nombre, email, password FROM Usuario WHERE id = ?", id);
        }

        @Override
        public boolean delateById(int id) {
            return deleteById(id);
        }

        @Override
        public boolean deleteById(int id) {
            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM Usuario WHERE id = ?")) {
                statement.setInt(1, id);
                return statement.executeUpdate() > 0;
            } catch (SQLException e) {
                throw new IllegalStateException("No se pudo eliminar el usuario", e);
            }
        }

        @Override
        public Usuario update(Usuario usuario) {
            String sql = "UPDATE Usuario SET nombre = ?, password = ? WHERE id = ?";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, usuario.getNombre());
                statement.setString(2, usuario.getPassword());
                statement.setInt(3, usuario.getId());
                statement.executeUpdate();
                return findById(usuario.getId());
            } catch (SQLException e) {
                throw new IllegalStateException("No se pudo actualizar el usuario", e);
            }
        }

        private Usuario findOne(String sql, String value) {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, value);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? map(resultSet) : null;
                }
            } catch (SQLException e) {
                throw new IllegalStateException("No se pudo consultar el usuario", e);
            }
        }

        private Usuario findOne(String sql, int value) {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, value);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? map(resultSet) : null;
                }
            } catch (SQLException e) {
                throw new IllegalStateException("No se pudo consultar el usuario", e);
            }
        }

        private Usuario map(ResultSet resultSet) throws SQLException {
            return new Usuario(
                    resultSet.getString("nombre"),
                    resultSet.getString("email"),
                    resultSet.getString("password"),
                    resultSet.getInt("id"));
        }
    }
}
