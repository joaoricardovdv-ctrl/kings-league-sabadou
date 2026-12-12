package com.example.data.repository

import com.example.data.remote.LEAGUE_ID
import com.example.data.remote.MatchDoc
import com.example.data.remote.MatchEventDoc
import com.example.data.remote.PlayerDoc
import com.example.data.remote.RoundDoc
import com.example.data.remote.TeamDoc

object TournamentSeedData {

    /**
     * Lista oficial dos 28 mensalistas da Kings League Sabadou.
     */
    val officialMensalistas: List<String> = listOf(
        "Sostinho",
        "Arthur",
        "Bruno Barbosa",
        "Bruno Henrique",
        "Kadu",
        "Heytor",
        "Ricardo",
        "Marconi",
        "Marinho",
        "Murilo",
        "Gabriel",
        "Socó",
        "Sostenes Pai",
        "Wellington",
        "Andrezinho",
        "Brito",
        "Sorriso",
        "Henryque",
        "Otavio",
        "Raul",
        "Macaxeira",
        "Pedrinho",
        "Poli",
        "Rafael",
        "Sanderson",
        "Tarcisio",
        "Tony",
        "Will"
    )

    fun teams(): List<TeamDoc> = listOf(
        // Grupo A (3 times)
        TeamDoc("team_sabadou", LEAGUE_ID, "Sabadou FC", "SAB", "#132054", "#E11D2E", "drawable:crest_sabadou", "A"),
        TeamDoc("team_imperio", LEAGUE_ID, "Império Ouro", "IMP", "#18181B", "#D4AF37", "drawable:crest_imperio", "A"),
        TeamDoc("team_esmeralda", LEAGUE_ID, "Esmeralda Utd", "ESM", "#065F46", "#10B981", "drawable:crest_esmeralda", "A"),
        // Grupo B (3 times)
        TeamDoc("team_cyber", LEAGUE_ID, "Cyber Atlântico", "CYB", "#4C1D95", "#06B6D4", "drawable:crest_cyber", "B"),
        TeamDoc("team_furia", LEAGUE_ID, "Fúria Leões", "FUR", "#991B1B", "#D4AF37", "drawable:crest_furia", "B"),
        TeamDoc("team_aguia", LEAGUE_ID, "Águia Laranja", "AGU", "#1F2937", "#F97316", "drawable:crest_atletico", "B")
    )

    /**
     * 42 vagas oficiais distribuídas nos 6 times (7 jogadores por time):
     * 28 mensalistas oficiais + 14 vagas/convidados complementares (editáveis e realocáveis pela diretoria).
     */
    fun players(): List<PlayerDoc> = listOf(
        // Sabadou FC (5 mensalistas + 2 convidados)
        PlayerDoc("p_sab_1", LEAGUE_ID, "Sostinho", "team_sabadou", true, "Mensalista", 10L),
        PlayerDoc("p_sab_2", LEAGUE_ID, "Arthur", "team_sabadou", true, "Mensalista", 7L),
        PlayerDoc("p_sab_3", LEAGUE_ID, "Bruno Barbosa", "team_sabadou", true, "Mensalista", 9L),
        PlayerDoc("p_sab_4", LEAGUE_ID, "Bruno Henrique", "team_sabadou", true, "Mensalista", 5L),
        PlayerDoc("p_sab_5", LEAGUE_ID, "Kadu", "team_sabadou", true, "Mensalista", 1L),
        PlayerDoc("p_sab_6", LEAGUE_ID, "Convidado 01", "team_sabadou", false, "Convidado", 11L),
        PlayerDoc("p_sab_7", LEAGUE_ID, "Convidado 02", "team_sabadou", false, "Convidado", 14L),

        // Império Ouro (5 mensalistas + 2 convidados)
        PlayerDoc("p_imp_1", LEAGUE_ID, "Heytor", "team_imperio", true, "Mensalista", 9L),
        PlayerDoc("p_imp_2", LEAGUE_ID, "Ricardo", "team_imperio", true, "Mensalista", 10L),
        PlayerDoc("p_imp_3", LEAGUE_ID, "Marconi", "team_imperio", true, "Mensalista", 8L),
        PlayerDoc("p_imp_4", LEAGUE_ID, "Marinho", "team_imperio", true, "Mensalista", 4L),
        PlayerDoc("p_imp_5", LEAGUE_ID, "Murilo", "team_imperio", true, "Mensalista", 12L),
        PlayerDoc("p_imp_6", LEAGUE_ID, "Convidado 03", "team_imperio", false, "Convidado", 17L),
        PlayerDoc("p_imp_7", LEAGUE_ID, "Convidado 04", "team_imperio", false, "Convidado", 21L),

        // Esmeralda Utd (5 mensalistas + 2 convidados)
        PlayerDoc("p_esm_1", LEAGUE_ID, "Gabriel", "team_esmeralda", true, "Mensalista", 11L),
        PlayerDoc("p_esm_2", LEAGUE_ID, "Socó", "team_esmeralda", true, "Mensalista", 10L),
        PlayerDoc("p_esm_3", LEAGUE_ID, "Sostenes Pai", "team_esmeralda", true, "Mensalista", 6L),
        PlayerDoc("p_esm_4", LEAGUE_ID, "Wellington", "team_esmeralda", true, "Mensalista", 3L),
        PlayerDoc("p_esm_5", LEAGUE_ID, "Andrezinho", "team_esmeralda", true, "Mensalista", 1L),
        PlayerDoc("p_esm_6", LEAGUE_ID, "Convidado 05", "team_esmeralda", false, "Convidado", 19L),
        PlayerDoc("p_esm_7", LEAGUE_ID, "Convidado 06", "team_esmeralda", false, "Convidado", 23L),

        // Cyber Atlântico (5 mensalistas + 2 convidados)
        PlayerDoc("p_cyb_1", LEAGUE_ID, "Brito", "team_cyber", true, "Mensalista", 7L),
        PlayerDoc("p_cyb_2", LEAGUE_ID, "Sorriso", "team_cyber", true, "Mensalista", 10L),
        PlayerDoc("p_cyb_3", LEAGUE_ID, "Henryque", "team_cyber", true, "Mensalista", 9L),
        PlayerDoc("p_cyb_4", LEAGUE_ID, "Otavio", "team_cyber", true, "Mensalista", 5L),
        PlayerDoc("p_cyb_5", LEAGUE_ID, "Raul", "team_cyber", true, "Mensalista", 1L),
        PlayerDoc("p_cyb_6", LEAGUE_ID, "Convidado 07", "team_cyber", false, "Convidado", 15L),
        PlayerDoc("p_cyb_7", LEAGUE_ID, "Convidado 08", "team_cyber", false, "Convidado", 20L),

        // Fúria Leões (4 mensalistas + 3 convidados)
        PlayerDoc("p_fur_1", LEAGUE_ID, "Macaxeira", "team_furia", true, "Mensalista", 9L),
        PlayerDoc("p_fur_2", LEAGUE_ID, "Pedrinho", "team_furia", true, "Mensalista", 10L),
        PlayerDoc("p_fur_3", LEAGUE_ID, "Poli", "team_furia", true, "Mensalista", 8L),
        PlayerDoc("p_fur_4", LEAGUE_ID, "Rafael", "team_furia", true, "Mensalista", 4L),
        PlayerDoc("p_fur_5", LEAGUE_ID, "Convidado 09", "team_furia", true, "Convidado", 1L),
        PlayerDoc("p_fur_6", LEAGUE_ID, "Convidado 10", "team_furia", false, "Convidado", 18L),
        PlayerDoc("p_fur_7", LEAGUE_ID, "Convidado 11", "team_furia", false, "Convidado", 22L),

        // Águia Laranja (4 mensalistas + 3 convidados)
        PlayerDoc("p_agu_1", LEAGUE_ID, "Sanderson", "team_aguia", true, "Mensalista", 10L),
        PlayerDoc("p_agu_2", LEAGUE_ID, "Tarcisio", "team_aguia", true, "Mensalista", 7L),
        PlayerDoc("p_agu_3", LEAGUE_ID, "Tony", "team_aguia", true, "Mensalista", 11L),
        PlayerDoc("p_agu_4", LEAGUE_ID, "Will", "team_aguia", true, "Mensalista", 3L),
        PlayerDoc("p_agu_5", LEAGUE_ID, "Convidado 12", "team_aguia", true, "Convidado", 1L),
        PlayerDoc("p_agu_6", LEAGUE_ID, "Convidado 13", "team_aguia", false, "Convidado", 16L),
        PlayerDoc("p_agu_7", LEAGUE_ID, "Convidado 14", "team_aguia", false, "Convidado", 25L)
    )

    private val defaultSchedule: DoubleRoundRobinSchedule by lazy {
        TournamentCalculator.generateDoubleRoundRobinSchedule(
            teams = teams(),
            publishedTurn1Count = 0
        )
    }

    fun rounds(): List<RoundDoc> = defaultSchedule.rounds

    fun matches(): List<MatchDoc> = defaultSchedule.matches

    /**
     * Torneio inicia com estatísticas zeradas (sem eventos fictícios).
     */
    fun events(): List<MatchEventDoc> = emptyList()
}
