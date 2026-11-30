package db.model

import db.conn.{EpisodeManager, SeasonEpisodeManager}
import util.OrderingUtil.{OrderingOptionalInt, OrderingOptionalLocalDate}

import java.sql.Statement
import java.time.LocalDate

object Model {
  trait IdEntity { val id: Int }
  trait NamedIdEntity extends IdEntity { val name: Option[String] }
  case class City(id: Int, name: Option[String]) extends NamedIdEntity
  case class Season(id: Int, name: Option[String]) extends NamedIdEntity
  case class Episode(id: Int, name: Option[String], roundId: Int) extends NamedIdEntity
  case class Team(id: Int, name: Option[String], cityId: Int) extends NamedIdEntity
  case class SeasonTeam(seasonId: Int, teamId: Int)
  case class SeasonTeamRound(seasonId: Int, teamId: Int, roundId: Int)
  case class SeasonEpisode(seasonId: Int, episodeId: Int, team1Id: Option[Int], team2Id: Option[Int],
                           score1: Option[Int], score2: Option[Int], date: Option[LocalDate],
                           isTeam1Win: Boolean, isLoserInRepechage: Boolean,
                           roundId: Option[Int] = None, winningTeamId: Option[Int] = None,
                           losingTeamId: Option[Int] = None, losingScore: Option[Int] = None)
  
  object Round {
    val roundIdFirstRound = -1
    val roundIdRepechage = -2
    private val roundIdSecondRound = -3
    val roundIdQuarterFinal = -4
    private val roundIdSemiFinal = -5
    private val roundIdFinal = -6
    val roundIdNameMap: Map[Int, String] = Map(
      roundIdFirstRound -> "First round",
      roundIdRepechage -> "Repechage",
      roundIdSecondRound -> "Second round",
      roundIdQuarterFinal -> "Quarter final",
      roundIdSemiFinal -> "Semi final",
      roundIdFinal -> "Final"
    )
    val roundIdWinnerMap: Map[Int, Int] = Map(
      roundIdFirstRound -> roundIdSecondRound,
      roundIdRepechage -> roundIdSecondRound,
      roundIdSecondRound -> roundIdQuarterFinal,
      roundIdQuarterFinal -> roundIdSemiFinal,
      roundIdSemiFinal -> roundIdFinal
    )
  }

  object SeasonEpisode {
    def getSeasonEpisodesOrdered(seasonId: Int, stat: Statement): Seq[SeasonEpisode] = {
      val episodes = new EpisodeManager(stat).getList()
      val seasonEpisodes = new SeasonEpisodeManager(stat).getList(seasonId)

      seasonEpisodes.map(withHelpFields(_, episodes))
        .sortBy(_.date)(using OrderingOptionalLocalDate)
        .sortBy(_.roundId.map(_ * -1))(using OrderingOptionalInt)
    }

    def getEpisodesForRound(seasonId: Int, roundId: Int, stat: Statement): Seq[SeasonEpisode] =
      sliceEpisodesByRoundId(getSeasonEpisodesOrdered(seasonId, stat), roundId)

    def sliceEpisodesByRoundId(seasonEpisodes: Seq[SeasonEpisode], roundId: Int): Seq[SeasonEpisode] =
      seasonEpisodes.dropWhile(se => !se.roundId.contains(roundId))
        .takeWhile(_.roundId.contains(roundId))

    def withHelpFields(seasonEpisode: SeasonEpisode, stat: Statement): SeasonEpisode =
      withHelpFields(seasonEpisode, new EpisodeManager(stat).getList())

    private def withHelpFields(seasonEpisode: SeasonEpisode, episodes: Seq[Episode]): SeasonEpisode = {
      val maybeScoreBasedData = for {
        _ <- seasonEpisode.date
        (teamWinId, teamLoseId, scoreLose) = if (seasonEpisode.isTeam1Win)
          (seasonEpisode.team1Id, seasonEpisode.team2Id, seasonEpisode.score2)
        else
          (seasonEpisode.team2Id, seasonEpisode.team1Id, seasonEpisode.score1)
      } yield (teamWinId, teamLoseId, scoreLose)

      seasonEpisode.copy(
        roundId = episodes.collectFirst { case e if e.id == seasonEpisode.episodeId => e.roundId },
        winningTeamId = maybeScoreBasedData.flatMap(_._1),
        losingTeamId = maybeScoreBasedData.flatMap(_._2),
        losingScore = maybeScoreBasedData.flatMap(_._3)
      )
    }
  }
}
