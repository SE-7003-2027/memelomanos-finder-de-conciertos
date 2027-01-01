ALTER TABLE concierto
    ADD COLUMN tipo VARCHAR(20) NOT NULL DEFAULT 'CONCIERTO'
    CHECK (tipo IN ('CONCIERTO', 'FESTIVAL'));

CREATE TABLE concierto_artista (
    concierto_id BIGINT NOT NULL REFERENCES concierto (id) ON DELETE CASCADE,
    posicion     INTEGER NOT NULL,
    artista      VARCHAR(255) NOT NULL,
    PRIMARY KEY (concierto_id, posicion)
);
