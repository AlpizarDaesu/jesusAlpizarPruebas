package com.fca.desarrollo.funcionales;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.openqa.selenium.By;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Pruebas Funcionales MERN CRUD con Selenium 4.54.0 y Microsoft Edge")
public class MernCrudTest {

    private static final String baseUrl = "https://mern-crud-mpfr.onrender.com/";
    private static final String emailPrueba = "prueba." + System.currentTimeMillis() + "@correo.com";

    private WebDriver driver;
    private WebDriverWait wait;

    @BeforeEach
    void setUp() {
        EdgeOptions options = new EdgeOptions();
        options.addArguments("--headless=new");
        options.addArguments("--no-sandbox");
        options.addArguments("--disable-dev-shm-usage");
        options.addArguments("--window-size=1920,1080");

        // Selenium 4.54.0 incluye Selenium Manager, que gestiona msedgedriver
        // automáticamente
        driver = new EdgeDriver(options);
        driver.manage().window().maximize();
        wait = new WebDriverWait(driver, Duration.ofSeconds(20));

        driver.get(baseUrl);
        // Esperar a que cargue el botón principal "Add New"
        wait.until(ExpectedConditions.elementToBeClickable(By.xpath("//button[contains(., 'Add New')]")));
    }

    @AfterEach
    void tearDown() {
        if (driver != null) {
            driver.quit();
        }
    }

    @Test
    @Order(1)
    @DisplayName("1. Camino feliz: Crear un usuario nuevo exitosamente")
    void testCrearUsuarioCaminoFeliz() {
        String nombre = "Usuario Prueba";
        String edad = "25";

        // 1. Abrir modal, llenar formulario y enviar
        crearUsuario(nombre, emailPrueba, edad);

        // 2. Verificar mensaje de éxito
        WebElement mensajeExito = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath(
                        "//div[contains(@class,'modal')]//div[contains(@class,'positive') or contains(@class,'green')]")));
        String textoExito = mensajeExito.getText();
        assertTrue(mensajeExito.isDisplayed(), "Debe mostrarse el mensaje de éxito al crear el usuario");
        assertTrue(textoExito.contains("Nice one!"), "Debe contener 'Nice one!', pero mostró: " + textoExito);
        assertTrue(textoExito.contains("Successfully added!"),
                "Debe contener 'Successfully added!', pero mostró: " + textoExito);
    }

    @Test
    @Order(2)
    @DisplayName("2. Camino repetido: Intentar crear un usuario con el mismo email ya registrado")
    void testCrearUsuarioEmailRepetido() {
        // 1. Intentar crear otro usuario con el mismo email creado en la prueba
        // anterior
        crearUsuario("Usuario Repetido", emailPrueba, "30");

        // 2. Esperar explícitamente el mensaje con 'Woah!' dentro del modal
        WebElement mensajeError = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//div[contains(@class,'modal')]//div[contains(@class,'message') and contains(.,'Woah!')]")));
        String textoError = mensajeError.getText();
        assertTrue(mensajeError.isDisplayed(), "Debe mostrarse un mensaje de error cuando el email está repetido");
        assertTrue(textoError.contains("Woah!"), "Debe contener 'Woah!', pero mostró: " + textoError);
        assertTrue(textoError.contains("That email is already taken."),
                "Debe contener 'That email is already taken.', pero mostró: " + textoError);
    }

    @Test
    @Order(3)
    @DisplayName("3. Camino feliz: Actualizar un usuario existente")
    void testActualizarUsuarioCaminoFeliz() {
        String email = correoUnico("actualizar");
        crearUsuario("Usuario Antes", email, "25");
        cerrarModalActivo();

        WebElement modal = abrirModalEdicion(email);
        llenarFormularioUsuario(modal, "Usuario Actualizado", email, "31");
        clickSeguro(modal.findElement(By.xpath(".//button[normalize-space()='Save']")));
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//div[contains(@class,'modal')]//p[contains(., 'Successfully updated!')]")));

        WebElement filaActualizada = wait.until(ExpectedConditions.visibilityOfElementLocated(
                filaUsuarioConNombre(email, "Usuario Actualizado")));
        assertEquals("Usuario Actualizado", filaActualizada.findElements(By.tagName("td")).get(0).getText());
        assertEquals(email, filaActualizada.findElements(By.tagName("td")).get(1).getText());
        assertEquals("31", filaActualizada.findElements(By.tagName("td")).get(2).getText());
    }

    @Test
    @Order(4)
    @DisplayName("4. Camino no feliz: No actualiza un usuario con correo de formato incorrecto")
    void testActualizarUsuarioEmailInvalido() {
        String emailOriginal = correoUnico("invalido");
        crearUsuario("Usuario Original", emailOriginal, "25");
        cerrarModalActivo();

        WebElement modal = abrirModalEdicion(emailOriginal);
        WebElement inputNombre = modal.findElement(By.name("name"));
        inputNombre.clear();
        inputNombre.sendKeys("No debe actualizarse");

        WebElement inputEmail = modal.findElement(By.name("email"));
        inputEmail.clear();
        inputEmail.sendKeys("correo-invalido");
        assertFalse((Boolean) ((JavascriptExecutor) driver)
                .executeScript("return arguments[0].checkValidity();", inputEmail),
                "El navegador debe rechazar un correo con formato incorrecto");

        clickSeguro(modal.findElement(By.xpath(".//button[normalize-space()='Save']")));

        assertTrue(modal.isDisplayed(), "El formulario debe permanecer abierto mientras el correo sea inválido");
        WebElement filaOriginal = wait.until(ExpectedConditions.visibilityOfElementLocated(
                filaUsuarioConNombre(emailOriginal, "Usuario Original")));
        assertEquals(emailOriginal, filaOriginal.findElements(By.tagName("td")).get(1).getText());
    }

    @Test
    @Order(5)
    @DisplayName("5. Eliminar un usuario de la tabla")
    void testBorrarUsuario() {
        String email = correoUnico("borrar");
        crearUsuario("Usuario Para Borrar", email, "25");
        cerrarModalActivo();

        WebElement fila = esperarFilaUsuario(email);
        clickSeguro(fila.findElement(By.xpath(".//button[normalize-space()='Delete']")));

        WebElement modalConfirmacion = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("div.ui.modal.visible.active")));
        clickSeguro(modalConfirmacion.findElement(By.xpath(".//button[normalize-space()='Yes']")));

        wait.until(ExpectedConditions.invisibilityOfElementLocated(filaUsuario(email)));
        assertTrue(driver.findElements(filaUsuario(email)).isEmpty(),
                "El usuario eliminado no debe seguir en la tabla");
    }

    @Test
    @Order(6)
    @DisplayName("6. Buscar un usuario en la tabla")
    void testBuscarUsuarioEnLaTabla() {
        String email = correoUnico("buscar");
        crearUsuario("Usuario Para Buscar", email, "25");

        WebElement fila = esperarFilaUsuario(email);

        assertTrue(fila.isDisplayed());
        assertEquals("Usuario Para Buscar", fila.findElements(By.tagName("td")).get(0).getText());
        assertEquals(email, fila.findElements(By.tagName("td")).get(1).getText());
    }

    private void crearUsuario(String nombre, String email, String edad) {
        wait.until(ExpectedConditions.elementToBeClickable(
                By.xpath("//button[contains(., 'Add New')]"))).click();

        WebElement modal = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("div.ui.modal.visible.active")));

        llenarFormularioUsuario(modal, nombre, email, edad);
        seleccionarGenero(modal);

        JavascriptExecutor js = (JavascriptExecutor) driver;
        WebElement btnAdd = wait.until(ExpectedConditions.elementToBeClickable(
                By.xpath("//div[contains(@class,'modal')]//button[contains(@class,'green') and contains(.,'Add')]")));
        js.executeScript("arguments[0].scrollIntoView({block: 'center'});", btnAdd);
        btnAdd.click();
    }

    private void llenarFormularioUsuario(WebElement modal, String nombre, String email, String edad) {
        WebElement inputNombre = modal.findElement(By.name("name"));
        wait.until(ExpectedConditions.elementToBeClickable(inputNombre));
        inputNombre.clear();
        esperarValor(inputNombre, "");
        inputNombre.sendKeys(nombre);
        esperarValor(inputNombre, nombre);

        WebElement inputEmail = modal.findElement(By.name("email"));
        wait.until(ExpectedConditions.elementToBeClickable(inputEmail));
        inputEmail.clear();
        esperarValor(inputEmail, "");
        inputEmail.sendKeys(email);
        esperarValor(inputEmail, email);

        WebElement inputEdad = modal.findElement(By.name("age"));
        wait.until(ExpectedConditions.elementToBeClickable(inputEdad));
        inputEdad.clear();
        esperarValor(inputEdad, "");
        inputEdad.sendKeys(edad);
        esperarValor(inputEdad, edad);

    }

    private void seleccionarGenero(WebElement modal) {
        WebElement dropdown = modal.findElement(By.cssSelector("div.ui.selection.dropdown"));
        clickSeguro(dropdown);

        WebElement opcionMale = wait.until(ExpectedConditions.elementToBeClickable(
                By.xpath("//div[contains(@class,'menu') and contains(@class,'visible')]//span[text()='Male']")));
        opcionMale.click();
    }

    private WebElement abrirModalEdicion(String email) {
        WebElement fila = esperarFilaUsuario(email);
        clickSeguro(fila.findElement(By.xpath(".//button[normalize-space()='Edit']")));
        WebElement modal = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("div.ui.modal.visible.active")));
        esperarValor(modal.findElement(By.name("email")), email);
        return modal;
    }

    private void cerrarModalActivo() {
        By modalVisible = By.cssSelector("div.ui.modal.visible.active");
        WebElement modal = wait.until(ExpectedConditions.visibilityOfElementLocated(modalVisible));
        clickSeguro(modal.findElement(By.cssSelector(".close")));
        wait.until(ExpectedConditions.invisibilityOfElementLocated(modalVisible));
        wait.until(ExpectedConditions.invisibilityOfElementLocated(
                By.cssSelector("div.ui.dimmer.visible.active")));
    }

    private void esperarValor(WebElement elemento, String valor) {
        wait.until(d -> valor.equals(elemento.getDomProperty("value")));
    }

    private void clickSeguro(WebElement elemento) {
        ((JavascriptExecutor) driver).executeScript(
                "arguments[0].scrollIntoView({block: 'center', inline: 'center'});", elemento);
        wait.until(ExpectedConditions.elementToBeClickable(elemento));
        try {
            elemento.click();
        } catch (ElementClickInterceptedException e) {
            ((JavascriptExecutor) driver).executeScript("arguments[0].click();", elemento);
        }
    }

    private WebElement esperarFilaUsuario(String email) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(filaUsuario(email)));
    }

    private By filaUsuario(String email) {
        return By.xpath("//table//tbody/tr[td[normalize-space()='" + email + "']]");
    }

    private By filaUsuarioConNombre(String email, String nombre) {
        return By.xpath("//table//tbody/tr[td[normalize-space()='" + nombre + "']"
                + " and td[normalize-space()='" + email + "']]");
    }

    private String correoUnico(String prefijo) {
        return prefijo + "." + UUID.randomUUID().toString().substring(0, 8) + "@correo.com";
    }
}
