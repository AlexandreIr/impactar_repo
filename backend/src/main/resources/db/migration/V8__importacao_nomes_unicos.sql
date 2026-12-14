-- =====================================================================
-- V8 · Importação CSV (S2-02)
-- Evita "Escola X" e "escola x" duplicadas na mesma diretoria (e o mesmo para diretorias).
-- A importação compara nomes sem diferenciar maiúsculas; o banco garante a mesma regra.
-- Falha se já houver nomes repetidos com maiúsculas diferentes: conferir antes com
--   select lower(name), count(*) from regional_directorates group by 1 having count(*) > 1;
--   select directorate_id, lower(name), count(*) from schools group by 1, 2 having count(*) > 1;
-- =====================================================================

CREATE UNIQUE INDEX uq_regional_directorates_name_ci ON regional_directorates (lower(name));
CREATE UNIQUE INDEX uq_schools_directorate_name_ci   ON schools (directorate_id, lower(name));
