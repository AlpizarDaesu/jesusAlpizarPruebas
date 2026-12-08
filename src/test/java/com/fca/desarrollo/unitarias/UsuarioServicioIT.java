package com.fca.desarrollo.unitarias;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.Collections;
import java.util.List;

import org.dbunit.Assertion;
import org.dbunit.DatabaseTestCase;
import org.dbunit.database.DatabaseConnection;
import org.dbunit.database.IDatabaseConnection;
import org.dbunit.dataset.IDataSet;
import org.dbunit.dataset.ITable;
import org.dbunit.dataset.xml.FlatXmlDataSetBuilder;
import org.dbunit.dataset.xml.XmlDataSet;

import com.fca.desarrollo.unitarias.unitcrud.dao.DAOUsuarioMySQL;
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
        try (java.sql.Statement st = jdbcConnection.createStatement()) {
            st.execute("ALTER TABLE Usuario AUTO_INCREMENT = 1");
        }
        servicio = new UsuarioServicio(new DAOUsuarioMySQL(jdbcConnection));
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            if (jdbcConnection != null && !jdbcConnection.isClosed()) {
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
        assertDatabaseMatchesXml("/expected/usuarios-despues-de-crear.xml");
    }

    public void testActualizarUsuarioExistentePersisteLosCambios() throws Exception {
        Usuario actualizado = servicio.updateUser(
                new Usuario("Usuario inicial", "inicial@correo.com", "newpass123", 1));

        assertEquals("Usuario inicial", actualizado.getNombre());
        assertEquals("newpass123", actualizado.getPassword());
        ITable usuarios = queryTable("SELECT id, nombre, email, password FROM Usuario WHERE id = 1");
        assertEquals(1, usuarios.getRowCount());
        assertEquals("Usuario inicial", usuarios.getValue(0, "nombre"));
        assertEquals("newpass123", usuarios.getValue(0, "password"));
        assertDatabaseMatchesXml("/expected/usuario-password-actualizado.xml");
    }

    public void testCrearUsuarioConEmailInvalidoNoPersiste() throws Exception {
        Usuario resultado = servicio.createUser("Usuario inválido", "email-invalido", "password123");

        assertNull(resultado);
        assertEquals(1, queryTable("SELECT id FROM Usuario").getRowCount());
        assertDatabaseMatchesXml("/expected/usuario-inicial.xml");
    }

    public void testActualizarUsuarioInexistenteLanzaExcepcion() throws Exception {
        try {
            servicio.updateUser(new Usuario("No existe", "noexiste@correo.com", "password123", 999));
            fail("Se esperaba IllegalArgumentException para un usuario inexistente");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("999"));
        }
        assertEquals(1, queryTable("SELECT id FROM Usuario").getRowCount());
        assertDatabaseMatchesXml("/expected/usuario-inicial.xml");
    }

    public void testCrearUsuarioConEmailDuplicadoNoPersiste() throws Exception {
        Usuario resultado = servicio.createUser("Otro Nombre", "inicial@correo.com", "password123");

        assertNotNull(resultado);
        assertEquals(1, resultado.getId());
        assertEquals(1, queryTable("SELECT id FROM Usuario").getRowCount());
        assertDatabaseMatchesXml("/expected/usuario-inicial.xml");
    }

    public void testEliminarUsuarioExistenteLoBorraDeLaBaseDeDatos() throws Exception {
        boolean eliminado = servicio.deleteUser(1);

        assertTrue(eliminado);
        assertEquals(0, queryTable("SELECT id FROM Usuario WHERE id = 1").getRowCount());
        assertDatabaseMatchesXml("/expected/usuarios-vacios.xml");
    }

    public void testEliminarUsuarioInexistenteNoModificaLaBaseDeDatos() throws Exception {
        boolean eliminado = servicio.deleteUser(999);

        assertFalse(eliminado);
        assertEquals(1, queryTable("SELECT id FROM Usuario").getRowCount());
        assertDatabaseMatchesXml("/expected/usuario-inicial.xml");
    }

    public void testBuscarUsuarioPorEmailExistente() throws Exception {
        Usuario encontrado = servicio.findUserByEmail("inicial@correo.com");

        assertNotNull(encontrado);
        assertEquals("Usuario inicial", encontrado.getNombre());
        assertUsuariosCoincidenConXml(Collections.singletonList(encontrado), "/expected/usuario-inicial.xml");
        assertDatabaseMatchesXml("/expected/usuario-inicial.xml");
    }

    public void testBuscarUsuarioPorEmailInexistente() throws Exception {
        Usuario encontrado = servicio.findUserByEmail("no-existe@correo.com");

        assertNull(encontrado);
        assertUsuariosCoincidenConXml(Collections.<Usuario>emptyList(), "/expected/usuarios-vacios.xml");
        assertDatabaseMatchesXml("/expected/usuario-inicial.xml");
    }

    public void testBuscarTodosRetornaUsuarios() throws Exception {
        List<Usuario> usuarios = servicio.findAllUsers();

        assertNotNull(usuarios);
        assertEquals(1, usuarios.size());
        assertUsuariosCoincidenConXml(usuarios, "/expected/usuario-inicial.xml");
        assertDatabaseMatchesXml("/expected/usuario-inicial.xml");
    }

    public void testBuscarTodosSinUsuariosRetornaListaVacia() throws Exception {
        try (java.sql.Statement statement = jdbcConnection.createStatement()) {
            statement.executeUpdate("DELETE FROM Usuario");
        }

        List<Usuario> usuarios = servicio.findAllUsers();

        assertNotNull(usuarios);
        assertTrue(usuarios.isEmpty());
        assertUsuariosCoincidenConXml(usuarios, "/expected/usuarios-vacios.xml");
        assertDatabaseMatchesXml("/expected/usuarios-vacios.xml");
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

    private IDataSet loadExpectedXml(String resourcePath) throws Exception {
        try (InputStream expectedXml = getClass().getResourceAsStream(resourcePath)) {
            if (expectedXml == null) {
                throw new IOException("No se encontró el XML esperado: " + resourcePath);
            }
            return new XmlDataSet(expectedXml);
        }
    }

    private void assertDatabaseMatchesXml(String resourcePath) throws Exception {
        ITable expected = loadExpectedXml(resourcePath).getTable("Usuario");
        ITable actual = queryTable("SELECT id, nombre, email, password FROM Usuario ORDER BY id");
        Assertion.assertEquals(expected, actual);
    }

    private void assertUsuariosCoincidenConXml(List<Usuario> usuarios, String resourcePath) throws Exception {
        ITable expected = loadExpectedXml(resourcePath).getTable("Usuario");
        assertEquals("La cantidad de usuarios debe coincidir con el XML",
                expected.getRowCount(), usuarios.size());

        for (int row = 0; row < usuarios.size(); row++) {
            Usuario usuario = usuarios.get(row);
            assertEquals(String.valueOf(expected.getValue(row, "id")), String.valueOf(usuario.getId()));
            assertEquals(expected.getValue(row, "nombre"), usuario.getNombre());
            assertEquals(expected.getValue(row, "email"), usuario.getEmail());
            assertEquals(expected.getValue(row, "password"), usuario.getPassword());
        }
    }
}
