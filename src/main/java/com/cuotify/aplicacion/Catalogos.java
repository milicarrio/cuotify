package com.cuotify.aplicacion;

import com.cuotify.dominio.Comercio;
import com.cuotify.dominio.Emisor;
import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.Suscripcion;
import java.util.List;

/**
 * Los catálogos completos, para mostrarlos (por ejemplo, para armar un formulario).
 *
 * <p>Es una interfaz aparte de {@link RepositorioDeComercios} y
 * {@link RepositorioDeMediosDePago} a propósito: el caso de uso solo busca por id
 * y nunca lista, y no tiene por qué depender de métodos que no usa (segregación
 * de interfaces, la "I" de SOLID). Buscar para calcular y listar para mostrar
 * son dos necesidades de dos clientes distintos.
 */
public interface Catalogos {

    List<Comercio> comercios();

    List<MedioDePago> mediosDePago();

    List<Emisor> emisores();

    List<Suscripcion> suscripciones();
}
