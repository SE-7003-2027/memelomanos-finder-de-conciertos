
package com.memelomanos.finderconciertos.repository;

import com.memelomanos.finderconciertos.model.Concierto;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.ListJoin;
import java.time.LocalDate;
import org.springframework.data.jpa.domain.Specification;

public class ConciertoSpecifications {

    private ConciertoSpecifications() {
    }

    public static Specification<Concierto> porArtista(String artista) {
        String patron = "%" + artista.strip().toLowerCase() + "%";
        return (concierto, busqueda, constructor) -> {
            // Un festival puede tener varios artistas que coincidan con la búsqueda.
            busqueda.distinct(true);
            ListJoin<Concierto, String> cartel = concierto.joinList("artistas", JoinType.LEFT);
            return constructor.or(
                    constructor.like(constructor.lower(concierto.get("artista")), patron),
                    constructor.like(constructor.lower(cartel), patron));
        };
    }

    public static Specification<Concierto> porTipo(Concierto.Tipo tipo) {
        return (concierto, busqueda, constructor) -> constructor.equal(concierto.get("tipo"), tipo);
    }

    public static Specification<Concierto> porCiudad(String ciudad) {
        return (concierto, busqueda, constructor) ->
                constructor.like(
                        constructor.lower(concierto.get("ciudad")),
                        "%" + ciudad.strip().toLowerCase() + "%"
                );
    }

    public static Specification<Concierto> desdeFecha(LocalDate fechaDesde) {
        return (concierto, busqueda, constructor) ->
                constructor.greaterThanOrEqualTo(concierto.get("fecha"), fechaDesde);
    }

    public static Specification<Concierto> hastaFecha(LocalDate fechaHasta) {
        return (concierto, busqueda, constructor) ->
                constructor.lessThanOrEqualTo(concierto.get("fecha"), fechaHasta);
    }
}
