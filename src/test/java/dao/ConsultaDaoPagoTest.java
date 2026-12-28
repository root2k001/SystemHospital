package dao;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConsultaDaoPagoTest {

    @Test
    void pagoInmediatoEsSimulacionDeclarada() {
        assertEquals("Pagado (simulado)", ConsultaDao.estadoPagoDe("inmediato"));
        assertEquals("Pagado (simulado)", ConsultaDao.estadoPagoDe("INMEDIATO"));
    }

    @Test
    void pagoPresencialQuedaPendiente() {
        assertEquals("Pendiente", ConsultaDao.estadoPagoDe("presencial"));
        assertEquals("Pendiente", ConsultaDao.estadoPagoDe(null));
    }
}
