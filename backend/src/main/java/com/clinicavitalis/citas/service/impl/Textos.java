package com.clinicavitalis.citas.service.impl;

import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/** Limpieza de los textos que escribe el administrador (Apache Commons Lang). */
final class Textos {

    private static final Locale ES_PE = Locale.forLanguageTag("es-PE");

    private Textos() {
    }

    /** "  jorge   LUIS " -> "Jorge Luis" */
    static String nombrePropio(String texto) {
        String limpio = StringUtils.lowerCase(StringUtils.normalizeSpace(texto), ES_PE);
        return Arrays.stream(StringUtils.split(limpio, ' '))
                .map(StringUtils::capitalize)
                .collect(Collectors.joining(" "));
    }

    /** Quita espacios de más; si queda vacío devuelve null. */
    static String limpio(String texto) {
        return StringUtils.trimToNull(StringUtils.normalizeSpace(texto));
    }

    /** "  medicina   general " -> "Medicina general" (solo la primera letra en mayúscula). */
    static String oracion(String texto) {
        return StringUtils.capitalize(StringUtils.normalizeSpace(texto));
    }
}
