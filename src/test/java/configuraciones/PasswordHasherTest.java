package configuraciones;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    @Test
    void hashNuncaEsElTextoPlano() {
        String hash = PasswordHasher.hash("ClaveSegura1");
        assertNotEquals("ClaveSegura1", hash);
        assertFalse(hash.contains("ClaveSegura1"));
        assertTrue(hash.startsWith("$2a$") || hash.startsWith("$2b$") || hash.startsWith("$2y$"));
    }

    @Test
    void hashUsaSalDistintaEnCadaLlamada() {
        String first = PasswordHasher.hash("ClaveSegura1");
        String second = PasswordHasher.hash("ClaveSegura1");
        assertNotEquals(first, second);
        assertTrue(PasswordHasher.verify("ClaveSegura1", first));
        assertTrue(PasswordHasher.verify("ClaveSegura1", second));
    }

    @Test
    void verificaContrasenaValida() {
        String hash = PasswordHasher.hash("ClaveSegura1");
        assertTrue(PasswordHasher.verify("ClaveSegura1", hash));
    }

    @Test
    void rechazaContrasenaIncorrecta() {
        String hash = PasswordHasher.hash("ClaveSegura1");
        assertFalse(PasswordHasher.verify("otra-clave", hash));
    }

    @Test
    void rechazaTextoPlanoAlmacenadoComoSiFueraHash() {
        assertFalse(PasswordHasher.verify("ClaveSegura1", "ClaveSegura1"));
    }

    @Test
    void rechazaHashVacioONulo() {
        assertFalse(PasswordHasher.verify("ClaveSegura1", null));
        assertFalse(PasswordHasher.verify("ClaveSegura1", "  "));
        assertFalse(PasswordHasher.verify(null, PasswordHasher.hash("ClaveSegura1")));
    }

    @Test
    void hashRechazaContrasenaVacia() {
        assertThrows(IllegalArgumentException.class, () -> PasswordHasher.hash(""));
        assertThrows(IllegalArgumentException.class, () -> PasswordHasher.hash(null));
    }
}
