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
        @DisplayName("Camino feliz (límite inferior): Contraseña de exactamente 8 caracteres es válida")
        void createUser_PasswordOchoCaracteres_CreaExitosamente() {
            // Arrange
            String passOcho = "12345678"; // 8 caracteres

            // Act
            Usuario creado = usuarioServicio.createUser("Ana", "ana@correo.com", passOcho);

            // Assert
            assertNotNull(creado);
            assertEquals(passOcho, creado.getPassword());
            verify(dao, times(1)).save(any(Usuario.class));
            assertEquals(1, baseDeDatos.size());
        }

        @Test
        @DisplayName("Camino feliz (límite superior): Contraseña de exactamente 16 caracteres es válida")
        void createUser_PasswordDieciseisCaracteres_CreaExitosamente() {
            // Arrange
            String passDieciseis = "1234567890123456"; // 16 caracteres

            // Act
            Usuario creado = usuarioServicio.createUser("Beto", "beto@correo.com", passDieciseis);

            // Assert
            assertNotNull(creado);
            assertEquals(passDieciseis, creado.getPassword());
            verify(dao, times(1)).save(any(Usuario.class));
            assertEquals(1, baseDeDatos.size());
        }

        @Test
        @DisplayName("Camino triste: Nombre nulo retorna null y no persiste en BD")
        void createUser_NombreNulo_RetornaNullYNoGuardaEnBD() {
            // Arrange & Act
            Usuario resultado = usuarioServicio.createUser(null, "usuario@correo.com", "password123");

            // Assert
            assertNull(resultado, "Debe retornar null cuando el nombre es nulo");
            assertEquals(0, baseDeDatos.size(), "La base de datos no debe recibir registros");
            verify(dao, never()).save(any(Usuario.class));
        }

        @Test
        @DisplayName("Camino triste: Nombre vacío o con espacios en blanco retorna null y no persiste")
        void createUser_NombreVacioOEspacios_RetornaNullYNoGuardaEnBD() {
            // Arrange & Act
            Usuario resVacio = usuarioServicio.createUser("", "usuario@correo.com", "password123");
            Usuario resEspacios = usuarioServicio.createUser("     ", "usuario@correo.com", "password123");

            // Assert
            assertNull(resVacio, "Debe retornar null si el nombre está vacío");
            assertNull(resEspacios, "Debe retornar null si el nombre tiene solo espacios");
            assertEquals(0, baseDeDatos.size());
            verify(dao, never()).save(any(Usuario.class));
        }

        @Test
        @DisplayName("Camino triste: Email nulo retorna null y no persiste")
        void createUser_EmailNulo_RetornaNullYNoGuardaEnBD() {
            // Arrange & Act
            Usuario resultado = usuarioServicio.createUser("Usuario Valido", null, "password123");

            // Assert
            assertNull(resultado);
            assertEquals(0, baseDeDatos.size());
            verify(dao, never()).save(any(Usuario.class));
        }

        @Test
        @DisplayName("Camino triste: Email sin carácter '@' retorna null y no persiste")
        void createUser_EmailSinArroba_RetornaNullYNoGuardaEnBD() {
            // Arrange & Act
            Usuario resultado = usuarioServicio.createUser("Usuario Valido", "correosinempresa.com", "password123");

            // Assert
            assertNull(resultado, "Debe retornar null si el correo carece de '@'");
            assertEquals(0, baseDeDatos.size());
            verify(dao, never()).save(any(Usuario.class));
        }

        @Test
        @DisplayName("Camino triste: Contraseña nula retorna null y no persiste")
        void createUser_PasswordNula_RetornaNullYNoGuardaEnBD() {
            // Arrange & Act
            Usuario resultado = usuarioServicio.createUser("Usuario Valido", "usuario@correo.com", null);

            // Assert
            assertNull(resultado);
            assertEquals(0, baseDeDatos.size());
            verify(dao, never()).save(any(Usuario.class));
        }

        @Test
        @DisplayName("Camino triste: Contraseña menor a 8 caracteres (7 caracteres) retorna null y no persiste")
        void createUser_PasswordSieteCaracteres_RetornaNullYNoGuardaEnBD() {
            // Arrange: 7 caracteres (fuera del rango 8-16)
            String passSiete = "1234567";

            // Act
            Usuario resultado = usuarioServicio.createUser("Usuario Valido", "usuario@correo.com", passSiete);

            // Assert
            assertNull(resultado, "Debe retornar null si el password tiene menos de 8 caracteres");
            assertEquals(0, baseDeDatos.size());
            verify(dao, never()).save(any(Usuario.class));
        }

        @Test
        @DisplayName("Camino triste: Contraseña mayor a 16 caracteres (17 caracteres) retorna null y no persiste")
        void createUser_PasswordDiecisieteCaracteres_RetornaNullYNoGuardaEnBD() {
            // Arrange: 17 caracteres (fuera del rango 8-16)
            String passDiecisiete = "12345678901234567";

            // Act
            Usuario resultado = usuarioServicio.createUser("Usuario Valido", "usuario@correo.com", passDiecisiete);

            // Assert
            assertNull(resultado, "Debe retornar null si el password tiene más de 16 caracteres");
            assertEquals(0, baseDeDatos.size());
            verify(dao, never()).save(any(Usuario.class));
        }

        @Test
        @DisplayName("Caso especial: Email ya registrado retorna el usuario existente sin duplicar ni llamar a save()")
        void createUser_EmailYaExistente_RetornaUsuarioExistenteSinDuplicarNiLlamarSave() {
            // Arrange: Pre-poblar el HashMap con un usuario ya existente
            Usuario original = new Usuario("Original", "repetido@correo.com", "passwordOriginal123");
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

        @Test
        @DisplayName("Retorna una lista no nula cuando el DAO encuentra usuarios")
        void findAllUsers_DaoRetornaUsuarios_RetornaListaNoNula() {
            // Arrange
            List<Usuario> usuariosEsperados = new ArrayList<>();
            usuariosEsperados.add(new Usuario("Usuario", "usuario@correo.com", "password123"));
            when(dao.findAll()).thenReturn(usuariosEsperados);

            // Act
            List<Usuario> resultado = usuarioServicio.findAllUsers();

            // Assert
            assertNotNull(resultado, "La lista no debe ser null cuando el DAO encuentra usuarios");
            assertSame(usuariosEsperados, resultado);
            assertEquals(1, resultado.size());
            verify(dao, times(1)).findAll();
        }

        @Test
        @DisplayName("Camino feliz: Base de datos vacía retorna lista vacía (no null)")
        void findAllUsers_SinUsuariosEnBD_RetornaListaVacia() {
            // Arrange: BD vacía
            assertEquals(0, baseDeDatos.size());

            // Act
            List<Usuario> lista = usuarioServicio.findAllUsers();

            // Assert
            assertNotNull(lista, "Nunca debe retornar null");
            assertTrue(lista.isEmpty(), "La lista devuelta debe estar vacía");
            verify(dao, times(1)).findAll();
        }

        @Test
        @DisplayName("Camino triste / Edge Case: Si el DAO retorna null, el servicio retorna lista vacía segura")
        void findAllUsers_DaoRetornaNull_RetornaListaVaciaNuncaNull() {
            // Arrange: Forzar al DAO a retornar null
            when(dao.findAll()).thenReturn(null);

            // Act
            List<Usuario> lista = usuarioServicio.findAllUsers();

            // Assert
            assertNotNull(lista, "El servicio debe proteger contra retornos nulos del DAO");
            assertTrue(lista.isEmpty(), "Debe retornar una nueva lista vacía");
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

        @Test
        @DisplayName("Camino triste: Email no registrado en la BD retorna null")
        void findUserByEmail_EmailInexistente_RetornaNull() {
            // Arrange & Act
            Usuario noEncontrado = usuarioServicio.findUserByEmail("inexistente@correo.com");

            // Assert
            assertNull(noEncontrado, "Debe retornar null cuando el correo no existe");
            verify(dao, times(1)).findUserByEmail("inexistente@correo.com");
        }

        @Test
        @DisplayName("Camino triste: Email nulo retorna null")
        void findUserByEmail_EmailNulo_RetornaNull() {
            // Arrange & Act
            Usuario resultado = usuarioServicio.findUserByEmail(null);

            // Assert
            assertNull(resultado);
            verify(dao, times(1)).findUserByEmail(null);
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

        @Test
        @DisplayName("Camino triste: ID inexistente retorna null")
        void findUserById_IdInexistente_RetornaNull() {
            // Arrange & Act
            Usuario resultado = usuarioServicio.findUserById(9999);

            // Assert
            assertNull(resultado, "Debe retornar null si no existe ningún usuario con dicho ID");
            verify(dao, times(1)).findById(9999);
        }
    }

    // =========================================================================
    // 5. PRUEBAS PARA updateUser(user)
    // =========================================================================
    @Nested
    @DisplayName("Pruebas para updateUser()")
    class UpdateUserTests {

        @Test
        @DisplayName("Camino feliz: Actualización completa con nombre y password válidos")
        void updateUser_NombreYPasswordValidos_ActualizaYPersisteEnBD() {
            // Arrange: Crear usuario original
            Usuario original = usuarioServicio.createUser("Nombre Anterior", "cliente@correo.com", "antiguaClave123");
            int id = original.getId();

            // Datos a actualizar
            Usuario peticionActualizacion = new Usuario("Nombre Nuevo", "cliente@correo.com", "nuevaClave456");
            peticionActualizacion.setId(id);

            // Act
            Usuario actualizado = usuarioServicio.updateUser(peticionActualizacion);

            // Assert
            assertNotNull(actualizado);
            assertEquals("Nombre Nuevo", actualizado.getNombre());
            assertEquals("nuevaClave456", actualizado.getPassword());
            assertEquals(id, actualizado.getId());

            // Verificación del estado en el HashMap
            assertEquals("Nombre Nuevo", baseDeDatos.get(id).getNombre());
            assertEquals("nuevaClave456", baseDeDatos.get(id).getPassword());

            // Verificación mediante ArgumentCaptor
            verify(dao, times(1)).update(usuarioCaptor.capture());
            Usuario enviadoAlDao = usuarioCaptor.getValue();
            assertEquals("Nombre Nuevo", enviadoAlDao.getNombre());
            assertEquals("nuevaClave456", enviadoAlDao.getPassword());
        }

        @Test
        @DisplayName("Camino feliz parcial: Solo actualiza el nombre válido y mantiene la contraseña anterior intacta")
        void updateUser_SoloNombreValido_MantienePasswordAnterior() {
            // Arrange
            Usuario original = usuarioServicio.createUser("Nombre Anterior", "cliente@correo.com", "claveSegura123");
            int id = original.getId();

            // Petición con nombre nuevo y password nula
            Usuario peticion = new Usuario("Nombre Actualizado", "cliente@correo.com", null);
            peticion.setId(id);

            // Act
            Usuario actualizado = usuarioServicio.updateUser(peticion);

            // Assert
            assertEquals("Nombre Actualizado", actualizado.getNombre(), "El nombre debe haberse actualizado");
            assertEquals("claveSegura123", actualizado.getPassword(),
                    "La contraseña anterior debe conservarse intacta");
            assertEquals("claveSegura123", baseDeDatos.get(id).getPassword());

            verify(dao, times(1)).update(usuarioCaptor.capture());
            assertEquals("claveSegura123", usuarioCaptor.getValue().getPassword());
        }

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

        @Test
        @DisplayName("Camino triste / Edge Case: Actualización con nombre vacío y password fuera de rango no modifica valores previos")
        void updateUser_NombreVacioYPasswordInvalida_NoModificaCamposPrevios() {
            // Arrange: Crear usuario con password válida (14 caracteres: entre 8 y 16)
            String passwordValidaOriginal = "passEstable123";
            Usuario original = usuarioServicio.createUser("Nombre Estable", "cliente@correo.com",
                    passwordValidaOriginal);
            assertNotNull(original, "El usuario inicial debe crearse correctamente");
            int id = original.getId();

            // Petición con nombre solo espacios y password con longitud menor a 8 (5
            // caracteres: 'corta')
            Usuario peticionInvalida = new Usuario("    ", "cliente@correo.com", "corta");
            peticionInvalida.setId(id);

            // Act
            Usuario actualizado = usuarioServicio.updateUser(peticionInvalida);

            // Assert
            assertNotNull(actualizado);
            assertEquals("Nombre Estable", actualizado.getNombre(), "El nombre no debe ser reemplazado por espacios");
            assertEquals(passwordValidaOriginal, actualizado.getPassword(),
                    "El password no debe ser reemplazado por uno inválido");
            assertEquals("Nombre Estable", baseDeDatos.get(id).getNombre());
            assertEquals(passwordValidaOriginal, baseDeDatos.get(id).getPassword());

            verify(dao, times(1)).update(usuarioCaptor.capture());
            assertEquals("Nombre Estable", usuarioCaptor.getValue().getNombre());
            assertEquals(passwordValidaOriginal, usuarioCaptor.getValue().getPassword());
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
