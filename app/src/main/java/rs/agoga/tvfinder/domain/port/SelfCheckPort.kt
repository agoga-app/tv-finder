package rs.agoga.tvfinder.domain.port

import rs.agoga.tvfinder.domain.model.SelfCheckReport

/**
 * Samoprovera na uređaju (priča 5.5, pouka Wikidata 403, #218): jednim prolazom pokazuje da TV stvarno dobija
 * odgovore od TMDB-a i Wikidate i koje usluge iz kataloga su instalirane. Ne zove Claude. Nikad ne baca.
 */
interface SelfCheckPort {
    suspend fun run(): SelfCheckReport
}
