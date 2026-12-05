package com.cuotify.infraestructura.csv;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cuotify.dominio.Alcance;
import com.cuotify.dominio.Beneficio;
import com.cuotify.dominio.BeneficioCuotas;
import com.cuotify.dominio.Comercio;
import com.cuotify.dominio.Condiciones;
import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.Red;
import com.cuotify.dominio.TipoMedioDePago;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RepositoriosEnMemoriaTest {

    private static Beneficio cuotasEn(String comercioId) {
        return new BeneficioCuotas(new Condiciones(comercioId, Alcance.delMedio("naranja-x"), null,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)), 6);
    }

    @Test
    @DisplayName("beneficios: devuelve solo los del comercio pedido, y vacío si no tiene")
    void beneficiosPorComercio() {
        Beneficio enCarrefour = cuotasEn("carrefour");
        var repositorio = new RepositorioDeBeneficiosEnMemoria(List.of(enCarrefour, cuotasEn("cordiez")));

        assertEquals(List.of(enCarrefour), repositorio.delComercio("carrefour"));
        assertTrue(repositorio.delComercio("jumbo").isEmpty());
    }

    @Test
    @DisplayName("comercios: busca por id y rechaza ids repetidos")
    void comercios() {
        Comercio carrefour = new Comercio("carrefour", "Carrefour", "Supermercado");
        var repositorio = new RepositorioDeComerciosEnMemoria(List.of(carrefour));

        assertEquals(Optional.of(carrefour), repositorio.buscarPorId("carrefour"));
        assertEquals(Optional.empty(), repositorio.buscarPorId("jumbo"));
        assertThrows(IllegalArgumentException.class,
                () -> new RepositorioDeComerciosEnMemoria(List.of(carrefour, carrefour)));
    }

    @Test
    @DisplayName("medios de pago: busca por id y rechaza ids repetidos")
    void mediosDePago() {
        MedioDePago naranja = new MedioDePago("naranja-x", "Naranja X", TipoMedioDePago.TARJETA_CREDITO, "naranja-x", Red.VISA);
        var repositorio = new RepositorioDeMediosDePagoEnMemoria(List.of(naranja));

        assertEquals(Optional.of(naranja), repositorio.buscarPorId("naranja-x"));
        assertEquals(Optional.empty(), repositorio.buscarPorId("uala"));
        assertThrows(IllegalArgumentException.class,
                () -> new RepositorioDeMediosDePagoEnMemoria(List.of(naranja, naranja)));
    }
}
