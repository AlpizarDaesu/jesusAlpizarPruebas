package com.fca.desarrollo.unitarias;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.fca.desarrollo.unitarias.unitcrud.dao.IDAOUsuario;
import com.fca.desarrollo.unitarias.unitcrud.dao.modelo.Usuario;
import com.fca.desarrollo.unitarias.unitcrud.servicio.UsuarioServicio;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Pruebas Unitarias para UsuarioServicio")
public class UsuarioServicioTest {

    @Mock
    private IDAOUsuario dao;

    @InjectMocks
    private UsuarioServicio usuarioServicio;

    @Captor
    private ArgumentCaptor<Usuario> usuarioCaptor;

    // HashMap que simula el almacenamiento de la Base de Datos en memoria
    private HashMap<Integer, Usuario> baseDeDatos;
    private int autoIncrementId;

    @BeforeEach
    void setUp() {
        baseDeDatos = new HashMap<>();
        autoIncrementId = 1;

        // 1. Simulación findUserByEmail: busca en el HashMap por email ignorando
        // mayúsculas/minúsculas
        lenient().when(dao.findUserByEmail(anyString())).thenAnswer(invocation -> {
            String email = invocation.getArgument(0);
            if (email == null) {
                return null;
            }
            for (Usuario u : baseDeDatos.values()) {
                if (email.equalsIgnoreCase(u.getEmail())) {
                    return u;
                }
            }
            return null;
        });

        // 2. Simulación save: asigna ID incremental y almacena en el HashMap
        lenient().when(dao.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario usuario = invocation.getArgument(0);
            int nuevoId = autoIncrementId++;
            usuario.setId(nuevoId);
            baseDeDatos.put(nuevoId, usuario);
            return nuevoId;
        });

        // 3. Simulación findById: busca directamente por clave primaria (ID)
        lenient().when(dao.findById(anyInt())).thenAnswer(invocation -> {
            int id = invocation.getArgument(0);
            return baseDeDatos.get(id);
        });

        // 4. Simulación findAll: retorna una lista con todos los valores actuales del
        // HashMap
        lenient().when(dao.findAll()).thenAnswer(invocation -> new ArrayList<>(baseDeDatos.values()));

        // 5. Simulación update: actualiza el registro en el HashMap
        lenient().when(dao.update(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario usuario = invocation.getArgument(0);
            baseDeDatos.put(usuario.getId(), usuario);
            return usuario;
        });

        // 6. Simulación deleteById: remueve el registro del HashMap si existe
        lenient().when(dao.deleteById(anyInt())).thenAnswer(invocation -> {
            int id = invocation.getArgument(0);
            return baseDeDatos.remove(id) != null;
        });
    }

    // =========================================================================
    // 1. PRUEBAS PARA createUser(name, email, password)
    // =========================================================================
    @Nested
    @DisplayName("Pruebas para createUser()")
    class CreateUserTests {

        @Test
        @DisplayName("Camino feliz: Crea usuario correctamente, asigna ID generado y persiste en BD")
        void createUser_DatosValidos_RetornaUsuarioConIdYPersisteEnBD() {
            // Arrange
            String nombre = "Carlos Mendoza";
            String email = "carlos@correo.com";
            String password = "password123";

            // Act
            Usuario creado = usuarioServicio.createUser(nombre, email, password);

            // Assert
            assertNotNull(creado, "El usuario retornado no debe ser null");
            assertEquals(1, creado.getId(), "El ID asignado debe ser 1");
            assertEquals(nombre, creado.getNombre());
            assertEquals(email, creado.getEmail());
            assertEquals(password, creado.getPassword());

            // Verificación del estado en la Base de Datos (HashMap)
            assertEquals(1, baseDeDatos.size(), "El HashMap debe contener 1 registro");
            assertTrue(baseDeDatos.containsKey(1));
            assertEquals(nombre, baseDeDatos.get(1).getNombre());

            // Verificación mediante ArgumentCaptor
            verify(dao, times(1)).save(usuarioCaptor.capture());
            Usuario usuarioEnviadoAlDao = usuarioCaptor.getValue();
            assertEquals(nombre, usuarioEnviadoAlDao.getNombre());
            assertEquals(email, usuarioEnviadoAlDao.getEmail());
            assertEquals(password, usuarioEnviadoAlDao.getPassword());
        }

        @Test
        @DisplayName("Caso especial: Email ya registrado retorna el usuario existente sin duplicar ni llamar a save()")
        void createUser_EmailYaExistente_RetornaUsuarioExistenteSinDuplicarNiLlamarSave() {
            // Arrange: Pre-poblar el HashMap con un usuario ya existente
            Usuario original = new Usuario("Original12345asda1231", "repetido@correo.com", "passwordOriginal123");
            original.setId(5);
            baseDeDatos.put(5, original);
            int cantidadInicial = baseDeDatos.size();

            // Act: Intentar crear otro usuario con el mismo email pero con otros datos
            Usuario retornado = usuarioServicio.createUser("Nuevo Intento", "repetido@correo.com", "nuevaPassword123");

            // Assert
            assertNotNull(retornado);
            assertEquals(5, retornado.getId());
            assertEquals("Original", retornado.getNombre(), "Debe conservar los datos del usuario original existente");
            assertEquals("passwordOriginal123", retornado.getPassword());

            // La base de datos no debe sufrir alteraciones
            assertEquals(cantidadInicial, baseDeDatos.size(), "El tamaño de la base de datos no debe incrementarse");
            assertEquals(1, baseDeDatos.size());
            assertEquals("Original", baseDeDatos.get(5).getNombre());

            // El DAO solo buscó por email, jamás llamó a save()
            verify(dao, times(1)).findUserByEmail("repetido@correo.com");
            verify(dao, never()).save(any(Usuario.class));
        }
    }

    // =========================================================================
    // 2. PRUEBAS PARA findAllUsers()
    // =========================================================================
    @Nested
    @DisplayName("Pruebas para findAllUsers()")
    class FindAllUsersTests {

        @Test
        @DisplayName("Camino feliz: Retorna lista con todos los usuarios existentes en la base de datos")
        void findAllUsers_ConUsuariosEnBD_RetornaListaCompleta() {
            // Arrange
            usuarioServicio.createUser("Usuario 1", "u1@correo.com", "password123");
            usuarioServicio.createUser("Usuario 2", "u2@correo.com", "password456");

            // Act
            List<Usuario> lista = usuarioServicio.findAllUsers();

            // Assert
            assertNotNull(lista);
            assertEquals(2, lista.size(), "La lista debe contener los 2 usuarios registrados");
            verify(dao, times(1)).findAll();
        }
    }

    // =========================================================================
    // 3. PRUEBAS PARA findUserByEmail(email)
    // =========================================================================
    @Nested
    @DisplayName("Pruebas para findUserByEmail()")
    class FindUserByEmailTests {

        @Test
        @DisplayName("Camino feliz: Encuentra y retorna el usuario cuando el email existe en la BD")
        void findUserByEmail_EmailExistente_RetornaUsuario() {
            // Arrange
            Usuario creado = usuarioServicio.createUser("Diana", "diana@correo.com", "password123");

            // Act
            Usuario encontrado = usuarioServicio.findUserByEmail("diana@correo.com");

            // Assert
            assertNotNull(encontrado);
            assertEquals(creado.getId(), encontrado.getId());
            assertEquals("Diana", encontrado.getNombre());
            assertEquals("diana@correo.com", encontrado.getEmail());
            verify(dao, atLeastOnce()).findUserByEmail("diana@correo.com");
        }
    }

    // =========================================================================
    // 4. PRUEBAS PARA findUserById(id)
    // =========================================================================
    @Nested
    @DisplayName("Pruebas para findUserById()")
    class FindUserByIdTests {

        @Test
        @DisplayName("Camino feliz: Encuentra y retorna el usuario cuando el ID existe")
        void findUserById_IdExistente_RetornaUsuario() {
            // Arrange
            Usuario creado = usuarioServicio.createUser("Eduardo", "eduardo@correo.com", "password123");
            int id = creado.getId();

            // Act
            Usuario encontrado = usuarioServicio.findUserById(id);

            // Assert
            assertNotNull(encontrado);
            assertEquals(id, encontrado.getId());
            assertEquals("Eduardo", encontrado.getNombre());
            verify(dao, times(1)).findById(id);
        }
    }

    // =========================================================================
    // 5. PRUEBAS PARA updateUser(user)
    // =========================================================================
    @Nested
    @DisplayName("Pruebas para updateUser()")
    class UpdateUserTests {

        @Test
        @DisplayName("Camino feliz parcial: Solo actualiza password válida y mantiene el nombre anterior intacto")
        void updateUser_SoloPasswordValida_MantieneNombreAnterior() {
            // Arrange
            Usuario original = usuarioServicio.createUser("Nombre Fijo", "cliente@correo.com", "claveVieja123");
            int id = original.getId();

            // Petición con nombre vacío y password nueva válida
            Usuario peticion = new Usuario("", "cliente@correo.com", "claveNueva789");
            peticion.setId(id);

            // Act
            Usuario actualizado = usuarioServicio.updateUser(peticion);

            // Assert
            assertEquals("Nombre Fijo", actualizado.getNombre(),
                    "El nombre anterior no debe sobreescribirse si viene vacío");
            assertEquals("claveNueva789", actualizado.getPassword(), "La password debe haberse actualizado");
            assertEquals("Nombre Fijo", baseDeDatos.get(id).getNombre());

            verify(dao, times(1)).update(usuarioCaptor.capture());
            assertEquals("Nombre Fijo", usuarioCaptor.getValue().getNombre());
        }

        @Test
        @DisplayName("Camino triste: ID inexistente lanza IllegalArgumentException y nunca llama a update()")
        void updateUser_IdInexistente_LanzaIllegalArgumentException() {
            // Arrange: Petición con un ID no registrado en la BD
            Usuario usuarioNoExistente = new Usuario("Fantasma", "fantasma@correo.com", "password123");
            usuarioNoExistente.setId(999);

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
                usuarioServicio.updateUser(usuarioNoExistente);
            }, "Debe lanzar IllegalArgumentException cuando el usuario no existe");

            assertTrue(ex.getMessage().contains("999"));
            verify(dao, never()).update(any(Usuario.class));
        }
    }

    // =========================================================================
    // 6. PRUEBAS PARA deleteUser(id)
    // =========================================================================
    @Nested
    @DisplayName("Pruebas para deleteUser()")
    class DeleteUserTests {

        @Test
        @DisplayName("Camino feliz: Elimina usuario existente, reduce tamaño de BD y retorna true")
        void deleteUser_IdExistente_EliminaDeBDYRetornaTrue() {
            // Arrange: Insertar 2 usuarios en la base de datos
            Usuario u1 = usuarioServicio.createUser("User 1", "u1@correo.com", "password123");
            Usuario u2 = usuarioServicio.createUser("User 2", "u2@correo.com", "password123");
            int idAEliminar = u1.getId();

            assertEquals(2, baseDeDatos.size());
            assertTrue(baseDeDatos.containsKey(idAEliminar));

            // Act
            boolean eliminado = usuarioServicio.deleteUser(idAEliminar);

            // Assert
            assertTrue(eliminado, "deleteUser debe retornar true cuando la eliminación es exitosa");
            assertEquals(1, baseDeDatos.size(), "El tamaño de la base de datos debe disminuir a 1");
            assertFalse(baseDeDatos.containsKey(idAEliminar), "El ID eliminado ya no debe figurar en el HashMap");
            assertTrue(baseDeDatos.containsKey(u2.getId()), "El otro usuario debe permanecer intacto");

            // Verificaciones en el Mock
            verify(dao, times(1)).findById(idAEliminar);
            verify(dao, times(1)).deleteById(idAEliminar);
        }

        @Test
        @DisplayName("Camino triste: ID inexistente retorna false y NUNCA llama a dao.deleteById()")
        void deleteUser_IdInexistente_RetornaFalseYNuncaLlamaDeleteById() {
            // Arrange: BD vacía o ID que no existe
            int idInexistente = 999;
            assertEquals(0, baseDeDatos.size());

            // Act
            boolean resultado = usuarioServicio.deleteUser(idInexistente);

            // Assert
            assertFalse(resultado, "deleteUser debe retornar false si el usuario no existe");
            assertEquals(0, baseDeDatos.size(), "La base de datos debe permanecer sin cambios");

            // Verificaciones de invocación en el Mock
            verify(dao, times(1)).findById(idInexistente);
            verify(dao, never()).deleteById(anyInt());
        }
    }
}
