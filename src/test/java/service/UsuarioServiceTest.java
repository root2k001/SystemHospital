package service;

import dao.UsuariosDao;
import models.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuariosDao usuariosDao;

    private UsuarioService service;

    @BeforeEach
    void setUp() {
        service = new UsuarioService(usuariosDao,
                Clock.fixed(Instant.parse("2026-12-21T15:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void aceptaJpegPngGifYWebpConFirmaCorrecta() throws Exception {
        assertTrue(service.validarFoto(dataUrl("image/jpeg", jpegBytes())).startsWith("data:image/jpeg;base64,"));
        assertTrue(service.validarFoto(dataUrl("image/png", pngBytes())).startsWith("data:image/png;base64,"));
        assertTrue(service.validarFoto(dataUrl("image/gif", gifBytes())).startsWith("data:image/gif;base64,"));
        assertTrue(service.validarFoto(dataUrl("image/webp", webpBytes())).startsWith("data:image/webp;base64,"));
    }

    @Test
    void normalizaImageJpgAJpeg() throws Exception {
        String result = service.validarFoto(dataUrl("image/jpg", jpegBytes()));
        assertTrue(result.startsWith("data:image/jpeg;base64,"));
    }

    @Test
    void rechazaMimeNoPermitido() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> service.validarFoto("data:image/svg+xml;base64,PHN2Zz4="));
        assertEquals(400, error.getHttpStatus());
    }

    @Test
    void rechazaContenidoQueNoCoincideConElMime() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> service.validarFoto(dataUrl("image/png", jpegBytes())));
        assertEquals(400, error.getHttpStatus());
        assertTrue(error.getMessage().contains("no coincide"));
    }

    @Test
    void rechazaFotoDemasiadoGrande() {
        byte[] huge = new byte[400_001];
        huge[0] = (byte) 0xFF;
        huge[1] = (byte) 0xD8;
        huge[2] = (byte) 0xFF;
        BusinessException error = assertThrows(BusinessException.class,
                () -> service.validarFoto(dataUrl("image/jpeg", huge)));
        assertEquals(400, error.getHttpStatus());
        assertTrue(error.getMessage().contains("tamaño"));
    }

    @Test
    void rechazaPesoFueraDeRango() throws Exception {
        BusinessException bajo = assertThrows(BusinessException.class,
                () -> service.actualizarDatos(1, "ana@exampleclinic.test", "1.70", "1.9", "O+"));
        assertEquals(400, bajo.getHttpStatus());

        BusinessException alto = assertThrows(BusinessException.class,
                () -> service.actualizarDatos(1, "ana@exampleclinic.test", "1.70", "400.1", "O+"));
        assertEquals(400, alto.getHttpStatus());
        verify(usuariosDao, never()).actualizarPerfil(anyInt(), any(), any(), any(), any());
    }

    @Test
    void aceptaPesoEnLosLimites() throws Exception {
        stubPerfilOk();
        service.actualizarDatos(1, "ana@exampleclinic.test", "1.70", "2", "O+");
        service.actualizarDatos(1, "ana@exampleclinic.test", "1.70", "400", "O+");
        verify(usuariosDao).actualizarPerfil(eq(1), eq("1.7"), eq("2"), eq("O+"), eq("ana@exampleclinic.test"));
        verify(usuariosDao).actualizarPerfil(eq(1), eq("1.7"), eq("400"), eq("O+"), eq("ana@exampleclinic.test"));
    }

    @Test
    void rechazaAlturaFueraDeRango() throws Exception {
        BusinessException bajo = assertThrows(BusinessException.class,
                () -> service.actualizarDatos(1, "ana@exampleclinic.test", "0.39", "70", "O+"));
        assertEquals(400, bajo.getHttpStatus());

        BusinessException alto = assertThrows(BusinessException.class,
                () -> service.actualizarDatos(1, "ana@exampleclinic.test", "2.51", "70", "O+"));
        assertEquals(400, alto.getHttpStatus());
        verify(usuariosDao, never()).actualizarPerfil(anyInt(), any(), any(), any(), any());
    }

    @Test
    void aceptaAlturaEnLosLimites() throws Exception {
        stubPerfilOk();
        service.actualizarDatos(1, "ana@exampleclinic.test", "0.40", "70", "");
        service.actualizarDatos(1, "ana@exampleclinic.test", "2.50", "70", "");
        verify(usuariosDao).actualizarPerfil(eq(1), eq("0.4"), eq("70"), isNull(), eq("ana@exampleclinic.test"));
        verify(usuariosDao).actualizarPerfil(eq(1), eq("2.5"), eq("70"), isNull(), eq("ana@exampleclinic.test"));
    }

    @Test
    void rechazaPesoOAlturaNoNumericos() {
        assertEquals(400, assertThrows(BusinessException.class,
                () -> service.actualizarDatos(1, "ana@exampleclinic.test", "1.70", "abc", "O+"))
                .getHttpStatus());
        assertEquals(400, assertThrows(BusinessException.class,
                () -> service.actualizarDatos(1, "ana@exampleclinic.test", "alto", "70", "O+"))
                .getHttpStatus());
    }

    @Test
    void falloDeBaseAlActualizarPerfilSePropaga() throws Exception {
        when(usuariosDao.existeOtroUsuarioConCorreo(1, "ana@exampleclinic.test")).thenReturn(false);
        when(usuariosDao.actualizarPerfil(anyInt(), anyString(), anyString(), any(), anyString()))
                .thenThrow(new SQLException("disk error"));

        SQLException error = assertThrows(SQLException.class,
                () -> service.actualizarDatos(1, "ana@exampleclinic.test", "1.70", "70", "O+"));
        assertEquals("disk error", error.getMessage());
    }

    @Test
    void actualizacionSinFilasNoSeInformaComoExito() throws Exception {
        when(usuariosDao.existeOtroUsuarioConCorreo(1, "ana@exampleclinic.test")).thenReturn(false);
        when(usuariosDao.actualizarPerfil(anyInt(), anyString(), anyString(), any(), anyString()))
                .thenReturn(false);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.actualizarDatos(1, "ana@exampleclinic.test", "1.70", "70", "O+"));
        assertEquals(500, error.getHttpStatus());
    }

    @Test
    void datosClinicosOpcionalesEnBlancoNoPisanColumnasExistentes() throws Exception {
        Usuario almacenado = new Usuario();
        almacenado.setId(1);
        almacenado.setPeso("70");
        almacenado.setAltura("1.75");
        almacenado.setTipoDeSangre("O+");
        when(usuariosDao.actualizarDatosClinicosParcial(eq(1), eq(false), isNull(), eq(true), eq("1.75"), eq(false), isNull()))
                .thenReturn(true);
        when(usuariosDao.obtenerPorId(1)).thenReturn(almacenado);

        UsuarioService.DatosClinicos datos = service.actualizarDatosClinicosOpcionales(1, "", "1.75", "");

        assertEquals("70", datos.peso());
        assertEquals("1.75", datos.altura());
        assertEquals("O+", datos.tipoSangre());
        verify(usuariosDao, never()).actualizarDatosClinicos(anyInt(), any(), any(), any());
        verify(usuariosDao).actualizarDatosClinicosParcial(1, false, null, true, "1.75", false, null);
    }

    @Test
    void perfilParcialSoloActualizaCamposEnviados() throws Exception {
        Usuario almacenado = new Usuario();
        almacenado.setId(1);
        almacenado.setCorreo("ana.nueva@exampleclinic.test");
        almacenado.setPeso("71");
        almacenado.setAltura("1.68");
        almacenado.setTipoDeSangre("B+");
        when(usuariosDao.existeOtroUsuarioConCorreo(1, "ana.nueva@exampleclinic.test")).thenReturn(false);
        when(usuariosDao.actualizarPerfilParcial(
                eq(1), eq("ana.nueva@exampleclinic.test"),
                eq(false), isNull(), eq(false), isNull(), eq(false), isNull())).thenReturn(true);
        when(usuariosDao.obtenerPorId(1)).thenReturn(almacenado);

        Usuario actualizado = service.actualizarPerfilParcial(
                1, "ana.nueva@exampleclinic.test",
                false, null, false, null, false, null);

        assertEquals("71", actualizado.getPeso());
        assertEquals("B+", actualizado.getTipoDeSangre());
        verify(usuariosDao, never()).actualizarPerfil(anyInt(), any(), any(), any(), any());
    }

    @Test
    void perfilParcialPermiteBorrarPeso() throws Exception {
        Usuario almacenado = new Usuario();
        almacenado.setId(1);
        almacenado.setCorreo("ana@exampleclinic.test");
        almacenado.setPeso(null);
        almacenado.setAltura("1.70");
        almacenado.setTipoDeSangre("O+");
        when(usuariosDao.existeOtroUsuarioConCorreo(1, "ana@exampleclinic.test")).thenReturn(false);
        when(usuariosDao.actualizarPerfilParcial(
                eq(1), eq("ana@exampleclinic.test"),
                eq(true), eq(""), eq(false), isNull(), eq(false), isNull())).thenReturn(true);
        when(usuariosDao.obtenerPorId(1)).thenReturn(almacenado);

        Usuario actualizado = service.actualizarPerfilParcial(
                1, "ana@exampleclinic.test",
                true, "", false, null, false, null);

        assertEquals(null, actualizado.getPeso());
        verify(usuariosDao).actualizarPerfilParcial(1, "ana@exampleclinic.test", true, "", false, null, false, null);
    }

    @Test
    void actualizaDatosClinicosSinPedirCorreo() throws Exception {
        when(usuariosDao.actualizarDatosClinicos(1, "1.7", "70", "O+")).thenReturn(true);

        UsuarioService.DatosClinicos datos = service.actualizarDatosClinicos(1, "70", "1.70", "o+");

        assertEquals("70", datos.peso());
        assertEquals("1.7", datos.altura());
        assertEquals("O+", datos.tipoSangre());
        verify(usuariosDao).actualizarDatosClinicos(1, "1.7", "70", "O+");
        verify(usuariosDao, never()).actualizarPerfil(anyInt(), any(), any(), any(), any());
    }

    @Test
    void rechazaDatosClinicosInvalidos() {
        assertEquals(400, assertThrows(BusinessException.class,
                () -> service.actualizarDatosClinicos(1, "1.9", "1.70", "O+")).getHttpStatus());
        assertEquals(400, assertThrows(BusinessException.class,
                () -> service.actualizarDatosClinicos(1, "70", "3.10", "O+")).getHttpStatus());
        assertEquals(400, assertThrows(BusinessException.class,
                () -> service.actualizarDatosClinicos(1, "70", "1.70", "Z+")).getHttpStatus());
    }

    @Test
    void registrarRechazaCamposObligatoriosYFormatosInvalidos() {
        Usuario vacio = usuarioRegistro();
        vacio.setNombre(" ");
        assertEquals(400, assertThrows(BusinessException.class, () -> service.registrar(vacio)).getHttpStatus());

        Usuario dniMal = usuarioRegistro();
        dniMal.setDni("123");
        assertEquals("El DNI debe contener exactamente 8 dígitos.",
                assertThrows(BusinessException.class, () -> service.registrar(dniMal)).getMessage());

        Usuario correoMal = usuarioRegistro();
        correoMal.setCorreo("no-es-correo");
        assertEquals(400, assertThrows(BusinessException.class, () -> service.registrar(correoMal)).getHttpStatus());

        Usuario fechaFutura = usuarioRegistro();
        fechaFutura.setFechNac("2099-01-01");
        assertEquals("La fecha de nacimiento no puede ser futura.",
                assertThrows(BusinessException.class, () -> service.registrar(fechaFutura)).getMessage());
    }

    @Test
    void registrarCorreoDuplicadoDevuelve409() throws Exception {
        Usuario usuario = usuarioRegistro();
        when(usuariosDao.existeCorreo("ana.lopez@exampleclinic.test")).thenReturn(true);

        BusinessException error = assertThrows(BusinessException.class, () -> service.registrar(usuario));
        assertEquals(409, error.getHttpStatus());
        assertEquals("Ya existe un usuario registrado con ese correo.", error.getMessage());
        verify(usuariosDao, never()).registrarUsuario(any());
    }

    @Test
    void registrarTraduceViolacionUnicaDeCorreoA409() throws Exception {
        Usuario usuario = usuarioRegistro();
        when(usuariosDao.existeCorreo("ana.lopez@exampleclinic.test")).thenReturn(false);
        when(usuariosDao.existeDni("40111222")).thenReturn(false);
        when(usuariosDao.registrarUsuario(usuario)).thenThrow(new SQLException(
                "Violation of UNIQUE KEY constraint 'UQ_Usuarios_correo'.", "23000", 2627));

        BusinessException error = assertThrows(BusinessException.class, () -> service.registrar(usuario));
        assertEquals(409, error.getHttpStatus());
        assertEquals("Ya existe un usuario registrado con ese correo.", error.getMessage());
    }

    @Test
    void registrarUsuarioValidoPersisteComoTitular() throws Exception {
        Usuario usuario = usuarioRegistro();
        when(usuariosDao.existeCorreo("ana.lopez@exampleclinic.test")).thenReturn(false);
        when(usuariosDao.existeDni("40111222")).thenReturn(false);
        when(usuariosDao.registrarUsuario(usuario)).thenReturn(usuario);

        Usuario creado = service.registrar(usuario);
        assertEquals("titular", creado.getRol());
        verify(usuariosDao).registrarUsuario(usuario);
    }

    private Usuario usuarioRegistro() {
        Usuario usuario = new Usuario();
        usuario.setNombre("Ana");
        usuario.setApellido("Lopez");
        usuario.setDni("40111222");
        usuario.setCorreo("ana.lopez@exampleclinic.test");
        usuario.setContrasena("ClaveSegura1");
        usuario.setFechNac("1992-04-15");
        usuario.setSexo("Femenino");
        return usuario;
    }

    private void stubPerfilOk() throws SQLException {
        when(usuariosDao.existeOtroUsuarioConCorreo(1, "ana@exampleclinic.test")).thenReturn(false);
        when(usuariosDao.actualizarPerfil(anyInt(), anyString(), anyString(), any(), anyString()))
                .thenReturn(true);
    }

    private static String dataUrl(String mime, byte[] bytes) {
        return "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(bytes);
    }

    private static byte[] jpegBytes() {
        byte[] bytes = new byte[16];
        bytes[0] = (byte) 0xFF;
        bytes[1] = (byte) 0xD8;
        bytes[2] = (byte) 0xFF;
        return bytes;
    }

    private static byte[] pngBytes() {
        byte[] bytes = new byte[16];
        bytes[0] = (byte) 0x89;
        bytes[1] = 0x50;
        bytes[2] = 0x4E;
        bytes[3] = 0x47;
        return bytes;
    }

    private static byte[] gifBytes() {
        byte[] bytes = "GIF89a......".getBytes(StandardCharsets.US_ASCII);
        byte[] padded = new byte[16];
        System.arraycopy(bytes, 0, padded, 0, bytes.length);
        return padded;
    }

    private static byte[] webpBytes() {
        byte[] bytes = new byte[16];
        bytes[0] = 'R';
        bytes[1] = 'I';
        bytes[2] = 'F';
        bytes[3] = 'F';
        bytes[8] = 'W';
        bytes[9] = 'E';
        bytes[10] = 'B';
        bytes[11] = 'P';
        return bytes;
    }
}
