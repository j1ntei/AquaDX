package icu.samnyan.aqua.net.games.chu3

import com.fasterxml.jackson.annotation.JsonProperty
import ext.*
import icu.samnyan.aqua.net.db.AquaUserServices
import icu.samnyan.aqua.net.games.*
import icu.samnyan.aqua.net.utils.SUCCESS
import icu.samnyan.aqua.net.utils.chu3Scores
import icu.samnyan.aqua.sega.chusan.model.Chu3Repos
import icu.samnyan.aqua.sega.chusan.model.Chu3UserDataRepo
import icu.samnyan.aqua.sega.chusan.model.Chu3UserMusicDetailRepo
import icu.samnyan.aqua.sega.chusan.model.Chu3UserPlaylogRepo
import icu.samnyan.aqua.sega.chusan.model.userdata.Chu3UserData
import icu.samnyan.aqua.sega.chusan.model.userdata.Chu3UserFavorite
import icu.samnyan.aqua.sega.chusan.model.userdata.Chu3UserMisc
import icu.samnyan.aqua.sega.chusan.model.userdata.UserGameOption
import icu.samnyan.aqua.sega.general.model.Card
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RestController
import java.util.concurrent.ConcurrentHashMap
import kotlin.jvm.optionals.getOrNull
import kotlin.reflect.KMutableProperty1
import kotlin.reflect.full.declaredMemberProperties
import kotlin.reflect.full.memberProperties

@RestController
@API("api/v2/game/chu3")
class Chusan(
    override val us: AquaUserServices,
    override val playlogRepo: Chu3UserPlaylogRepo,
    override val userDataRepo: Chu3UserDataRepo,
    override val userMusicRepo: Chu3UserMusicDetailRepo,
    val rp: Chu3Repos
): GameApiController<Chu3UserData>("chu3", Chu3UserData::class) {
    override suspend fun trend(@RP username: Str): List<TrendOut> = us.cardByName(username) { card ->
        findTrend(playlogRepo.findByUserCardExtId(card.extId)
            .map { TrendLog(it.playDate.toString(), it.playerRating) })
    }

    // Only show > AAA rank
    override val shownRanks = chu3Scores.filter { it.first >= 95 * 10000 }

    override fun bestScoresForRanks(card: Card, plays: List<IGenericGamePlaylog>): List<ChartBest> =
        userMusicRepo.findByUserCardExtId(card.extId)
            .filter { it.scoreMax > 0 }
            .map { ChartBest(it.musicId, it.level, it.scoreMax) }

    // A later play or a medal upgrade need not be the play that set the best score.
    private val achievedAtSql = """
        (SELECT MIN(COALESCE(p.user_play_date, p.play_date))
         FROM chusan_user_playlog p
         WHERE p.user_id = m.user_id AND p.music_id = m.music_id
           AND p.level = m.level AND p.score = m.score_max)
    """.trimIndent()

    data class SongBest(
        val musicId: Int,
        val level: Int,
        val scoreMax: Int,
        @get:JsonProperty("isFullCombo") val isFullCombo: Boolean,
        @get:JsonProperty("isAllJustice") val isAllJustice: Boolean,
        val achievedAt: String?
    )

    @PostMapping("song-best")
    fun songBest(@RP token: String, @RP musicId: Int): List<SongBest> = us.jwt.auth(token) { user ->
        if (musicId < 0) 400 - "Invalid music ID"
        us.em.createNativeQuery("""
            SELECT m.level, m.score_max,
                   CASE WHEN m.is_full_combo THEN 1 ELSE 0 END,
                   CASE WHEN m.is_all_justice THEN 1 ELSE 0 END,
                   $achievedAtSql
            FROM chusan_user_music_detail m
            JOIN chusan_user_data u ON m.user_id = u.id
            WHERE u.card_id = :cardId AND m.music_id = :musicId AND m.score_max > 0
        """.trimIndent())
            .setParameter("cardId", user.ghostCard.id)
            .setParameter("musicId", musicId)
            .exec.map { row ->
                SongBest(musicId, row[0]!!.int, row[1]!!.int, row[2]!!.int == 1, row[3]!!.int == 1, row[4]?.toString())
            }
    }

    data class SongRank(
        val name: String,
        val username: String,
        val score: Int,
        val fullCombo: Boolean,
        val allJustice: Boolean,
        val achievedAt: String?
    )

    @API("song-ranking")
    fun songRanking(@RP musicId: Int, @RP level: Int): List<SongRank> {
        if (musicId < 0 || (level !in 0..4 && level != 10)) 400 - "Invalid chart"

        return us.em.createNativeQuery("""
            SELECT u.user_name, a.username, m.score_max, c.id,
                   CASE WHEN m.is_full_combo THEN 1 ELSE 0 END,
                   CASE WHEN m.is_all_justice THEN 1 ELSE 0 END,
                   $achievedAtSql
            FROM chusan_user_music_detail m
            JOIN chusan_user_data u ON m.user_id = u.id
            JOIN sega_card c ON u.card_id = c.id
            LEFT JOIN aqua_net_user a ON c.net_user_id = a.au_id
            WHERE m.music_id = :musicId AND m.level = :level AND m.score_max > 0
              AND NOT (c.ranking_banned OR COALESCE(a.opt_out_of_leaderboard, 0) OR c.status = 12)
            ORDER BY m.score_max DESC, c.id
        """.trimIndent())
            .setParameter("musicId", musicId)
            .setParameter("level", level)
            .setMaxResults(100)
            .exec.map { row ->
                SongRank(
                    name = row[0].toString(),
                    username = row[1]?.toString() ?: "user${row[3]}",
                    score = row[2]!!.int,
                    fullCombo = row[4]!!.int == 1,
                    allJustice = row[5]!!.int == 1,
                    achievedAt = row[6]?.toString()
                )
            }
    }

    override val settableFields: Map<String, (Chu3UserData, String) -> Unit> by lazy { mapOf(
        "userName" to usernameCheck(false),
        "nameplateId" to { u, v -> u.nameplateId = v.int },
        "frameId" to { u, v -> u.frameId = v.int },
        "trophyId" to { u, v -> u.trophyId = v.int },
        "trophyIdSub1" to { u, v -> u.trophyIdSub1 = v.int },
        "trophyIdSub2" to { u, v -> u.trophyIdSub2 = v.int },
        "mapIconId" to { u, v -> u.mapIconId = v.int },
        "voiceId" to { u, v -> u.voiceId = v.int },
        "stageId" to { u, v -> u.stageId = v.int },
        "characterId" to { u, v -> u.characterId = v.int },
        "avatarWear" to { u, v -> u.avatarWear = v.int },
        "avatarHead" to { u, v -> u.avatarHead = v.int },
        "avatarFace" to { u, v -> u.avatarFace = v.int },
        "avatarSkin" to { u, v -> u.avatarSkin = v.int },
        "avatarItem" to { u, v -> u.avatarItem = v.int },
        "avatarFront" to { u, v -> u.avatarFront = v.int },
        "avatarBack" to { u, v -> u.avatarBack = v.int },

        "lastRomVersion" to { u, v -> u.lastRomVersion = v },
        "lastDataVersion" to { u, v -> u.lastDataVersion = v },
    ) }
    override val gettableFields: Set<String> = setOf("level", "playerRating")

    override suspend fun userSummary(@RP username: Str, @RP token: String?) = us.cardByName(username) { card ->
        // Summary values: total plays, player rating, server-wide ranking
        // number of each rank, max combo, number of full combo, number of all perfect
        val extra = rp.userGeneralData.findByUser_Card_ExtId(card.extId)
            .associate { it.propertyKey to it.propertyValue }

        val ratingComposition = mapOf(
            "recent10" to (extra["recent_rating_list"] ?: ""),
            "best30" to (extra["rating_base_list"] ?: ""),
            "hot10" to (extra["rating_hot_list"] ?: ""),
            "next10" to (extra["rating_next_list"] ?: ""),
            "new" to (extra["rating_new_list"] ?: ""),
        )

        val misc = rp.userMisc.findByUser_Card_ExtId(card.extId).firstOrNull()

        genericUserSummary(card, ratingComposition, null, misc?.favMusic)
    }

    /**
     * Added by Clansty for Bot
     * TODO: Reduce redundant code by combining with user-summary and user-music-from-list
     */
    @API("user-rating")
    suspend fun userRating(@RP username: Str) = us.cardByName(username) { card ->
        val extra = rp.userGeneralData.findByUser_Card_ExtId(card.extId)
            .associate { it.propertyKey to it.propertyValue }
        val best30Str = extra["rating_base_list"] ?: (400 - "No rating found")
        val recent10Str = extra["recent_rating_list"] ?: (400 - "No rating found")

        val best30 = best30Str.split(',').filterNot { it.isBlank() }.map { it.split(':') }
        val recent10 = recent10Str.split(',').filterNot { it.isBlank() }.map { it.split(':') }

        val musicIdList = listOf(
            best30.map { it[0].toInt() },
            recent10.map { it[0].toInt() },
        ).flatten()

        val userMusicList = rp.userMusicDetail.findByUser_Card_ExtIdAndMusicIdIn(card.extId, musicIdList)

        // Dont leak extId
        mapOf(
            "best30" to best30,
            "recent10" to recent10,
            "musicList" to userMusicList,
        )
    }

    @API("user-option")
    override suspend fun userOption(@RP token: String): Any? = us.jwt.auth(token) { u ->
        rp.userGameOption.findByUser_Card_ExtId(u.ghostCard.extId).getOrNull(0)
    }
    @API("user-option-set")
    override suspend fun userOptionSet(@RP token: String, @RP field: String, @RP value: Int): Any = us.jwt.auth(token) { u ->
        val gameOptions = rp.userGameOption.findSingleByUser_Card_ExtId(u.ghostCard.extId)
        val property = UserGameOption::class.memberProperties.filterIsInstance<KMutableProperty1<Any, Any?>>().find{ it.name == field }

        if (property != null && gameOptions != null) {
            property.setter.call(gameOptions, value)
            rp.userGameOption.save(gameOptions)
            200 - "Success"
        } else
            400 - "Invalid parameters"
    }

    // UserBox related APIs
    @API("user-box")
    fun userBox(@RP token: String) = us.jwt.auth(token) {
        val u = userDataRepo.findByCard(it.ghostCard) ?: (404 - "Game data not found")
        mapOf("user" to u, "items" to rp.userItem.findAllByUser(u))
    }

    @API("user-characters")
    fun userCharacters(@RP token: String) = us.jwt.auth(token) {
        val u = userDataRepo.findByCard(it.ghostCard) ?: (404 - "Game data not found")
        rp.userCharacter.findByUser(u)
    }

    @API("user-favorite")
    fun userFavorite(@RP token: String) = us.jwt.auth(token) {
        val u = userDataRepo.findByCard(it.ghostCard) ?: (404 - "Game data not found")
        rp.userFavorite.findByUser(u)
    }

    @Autowired lateinit var transManager: PlatformTransactionManager
    private val trans by lazy { TransactionTemplate(transManager) }
    private val favoriteLocks = ConcurrentHashMap<Long, Any>()

    @PostMapping("favorite-songs")
    fun favoriteSongs(@RP token: String): List<Int> = us.jwt.auth(token) { user ->
        rp.userMisc.findSingleByUser_Card_ExtId(user.ghostCard.extId)?.favMusic.orEmpty()
    }

    @PostMapping("favorite-song-set")
    fun setFavoriteSong(@RP token: String, @RP musicId: Int, @RP isAdd: Boolean): List<Int> = us.jwt.auth(token) { user ->
        if (musicId < 0) 400 - "Invalid music ID"

        synchronized(favoriteLocks.computeIfAbsent(user.auId) { Any() }) {
            trans.execute {
                val player = userDataRepo.findByCard(user.ghostCard) ?: (404 - "Game data not found")
                val misc = rp.userMisc.findSingleByUser(player) ?: Chu3UserMisc().apply { this.user = player }
                val current = misc.favMusic
                if (isAdd == (musicId in current)) return@execute current.toList()

                val updated = if (isAdd) current + musicId else current.filterNot { it == musicId }
                // IntegerListConverter stores semicolon-separated IDs in VARCHAR(1023).
                if (updated.joinToString(";").length > 1023) 400 - "Favorite list is full"
                misc.favMusic = updated.toMutableList()
                rp.userMisc.save(misc)
                cardService.updateCardTimestamp(user.ghostCard, name)
                updated
            }
        }
    }

    @PostMapping("user-favorite-set")
    fun userFavoriteSet(@RP token: String, @RP favType: Int, @RP itemKind: Int, @RP itemId: Int, @RP isAdd: Boolean) = us.jwt.auth(token) { user ->
        val validKind = when (favType) {
            Chu3UserFavorite.FAV_TYPE_ITEM -> itemKind == 3
            Chu3UserFavorite.FAV_TYPE_COLLECTION -> itemKind in setOf(1, 3, 8, 9, 13)
            else -> false
        }
        if (!validKind || itemId < 0) (400 - "Invalid parameters")

        synchronized(favoriteLocks.computeIfAbsent(user.auId) { Any() }) {
            trans.execute {
                val u = userDataRepo.findByCard(user.ghostCard) ?: (404 - "Game data not found")
                val existing = rp.userFavorite.findByUserAndFavTypeAndItemKindAndItemId(u, favType, itemKind, itemId)
                if (isAdd) {
                    if (existing == null) {
                        val limit = if (favType == Chu3UserFavorite.FAV_TYPE_ITEM) 50L else 30L
                        if (rp.userFavorite.countByUserAndFavTypeAndItemKind(u, favType, itemKind) >= limit) {
                            (400 - "Favorite list is full")
                        }
                        rp.userFavorite.save(Chu3UserFavorite(favType, itemKind, itemId).apply { this.user = u })
                        cardService.updateCardTimestamp(user.ghostCard, name)
                    }
                } else if (existing != null) {
                    rp.userFavorite.delete(existing)
                    cardService.updateCardTimestamp(user.ghostCard, name)
                }
            }
        }
        SUCCESS
    }
}
