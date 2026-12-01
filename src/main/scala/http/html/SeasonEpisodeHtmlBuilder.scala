package http.html

import db.conn.*
import db.model.Model.Round.*
import db.model.Model.SeasonEpisode.{getEpisodesForRound, getSeasonEpisodesOrdered, sliceEpisodesByRoundId, withHelpFields}
import db.model.Model.{City, SeasonEpisode, SeasonTeamRound, Team}
import http.html.HtmlUtil.{getCheckbox, getSelectOption, withHtmlTemplate}
import util.LocalDateUtil.{getLocalDateFromString, toDelimitedString}
import util.OptionUtil.equalsPure
import util.StringUtil.getStringFromOption

import java.sql.Statement

object SeasonEpisodeHtmlBuilder {
  private val cssAttrWinner = " class=\"winner\""
  private val cssAttrLosingScore = " class=\"losingScore\""
  private val cssAttrKnockedOut = " class=\"knockedOut\""

  def getHtmlSeasonEpisodePortal(seasonId: Int): String = withHtmlTemplate((stat: Statement) => {
    s"<div><input type=\"button\" onclick=\"insertSeasonEpisodes();\" value=\"Insert\" /></div>\n" +
    "<div id=\"divIns\"></div>\n" +
    "<table id=\"tblEp\"></table>\n" +
    s"<input id=\"inpSeasId\" type=\"hidden\" value=\"$seasonId\" />\n"
  }, Seq("seasonepisode"), Some(s"season/portal?id=$seasonId"), Some(s"loadSeasonEpisodeData()"))

  def getHtmlManageSeasonEpisode(seasonId: Int, episodeId: Int): String = withHtmlTemplate((stat: Statement) => {
    val seasonEpisode = withHelpFields(
      new SeasonEpisodeManager(stat).getSeasonEpisode(seasonId, episodeId).get, stat
    )
    val teamList = getTeamListForSeasonEpisode(seasonEpisode, stat)
    val optionsTeam1 = teamList.map(getSelectOption(_, seasonEpisode.team1Id))
    val optionsTeam2 = teamList.map(getSelectOption(_, seasonEpisode.team2Id))

    s"<div>Team 1: <select id=\"t1id\">\n$optionsTeam1</select>\n</div>\n" +
    s"<div>Team 2: <select id=\"t2id\">\n$optionsTeam2</select>\n</div>\n" +
    s"<div>Score 1: <input id=\"s1\" type=\"text\" value=\"${getStringFromOption(seasonEpisode.score1.map(_.toString))}\" />\n</div>\n" +
    s"<div>Score 2: <input id=\"s2\" type=\"text\" value=\"${getStringFromOption(seasonEpisode.score2.map(_.toString))}\" />\n</div>\n" +
    "<div>Date: <input id=\"dt\" type=\"text\" value=\"" +
      s"${getStringFromOption(seasonEpisode.date.map(toDelimitedString(_, "")))}\" /></div>\n" +
    s"<div>Team 1 win: ${getCheckbox("t1w", seasonEpisode.isTeam1Win)}</div>\n" +
    s"<div>Loser in repechage: ${getCheckbox("lr", seasonEpisode.isLoserInRepechage,
      !seasonEpisode.roundId.contains(roundIdFirstRound))}</div>\n" +
    "<div><input type=\"button\" onclick=\"handleUpd();\" value=\"Update\" /></div>\n" +
    "<div id=\"divUpd\"></div>" +
    s"<input id=\"sid\" type=\"hidden\" value=\"$seasonId\" />\n" +
    s"<input id=\"eid\" type=\"hidden\" value=\"$episodeId\" />\n"
  }, Seq("seasonepisode"), Some(s"seasonepisode/portal?sid=$seasonId"))

  def getSeasonEpisodeTableRows(seasonId: Int): String = DbManager.getStringFromStatement((stat: Statement) => {
    val episodes = new EpisodeManager(stat).getList()
    val teamIds = new SeasonTeamManager(stat).getTeamIdsForSeason(seasonId)
    val teams = new TeamManager(stat).getListForIds(teamIds)
    val cities = new CityManager(stat).getListForIds(teams.map(_.cityId))

    val seasonEpisodesOrdered = getSeasonEpisodesOrdered(seasonId, stat)
    val seasonEpisodesFirstRound = sliceEpisodesByRoundId(seasonEpisodesOrdered, roundIdFirstRound)
    val seasonEpisodesRepechage = sliceEpisodesByRoundId(seasonEpisodesOrdered, roundIdRepechage)
    val seasonEpisodesQuarterFinal = sliceEpisodesByRoundId(seasonEpisodesOrdered, roundIdQuarterFinal)

    val losingScoreThreshold = getLosingScoreThreshold(seasonEpisodesFirstRound)
    val teamIdsRepechage = seasonEpisodesRepechage.flatMap(se => Seq(se.team1Id, se.team2Id).flatten)

    "<tr><th>Team 1</th><th>Team 2</th><th>Score 1</th><th>Score 2</th><th>Round</th><th/></tr>\n" +
      seasonEpisodesOrdered.map(getSeasonEpisodeTableRow(_, teams, cities, losingScoreThreshold,
        teamIdsRepechage, seasonEpisodesQuarterFinal)).mkString
  })

  def getResultInsertSeasonEpisodes(seasonId: Int): String = DbManager.getStringFromStatement((stat: Statement) =>
    if (new SeasonEpisodeManager(stat).insertEpisodes(seasonId))
      "Insert successful"
    else
      "No insert performed"
  )

  def getResultUpdateSeasonEpisode(seasonId: Int, episodeId: Int,
                                   team1Id: Option[Int], team2Id: Option[Int],
                                   score1: Option[Int], score2: Option[Int],
                                   date: Option[String], isTeam1Win: Boolean,
                                   isLoserInRepechage: Boolean): String = DbManager.getStringFromStatement((stat: Statement) => {
    val seasonEpisode = SeasonEpisode(seasonId, episodeId, team1Id, team2Id, score1, score2,
      date.flatMap(getLocalDateFromString), isTeam1Win, isLoserInRepechage)
    new SeasonEpisodeManager(stat).updateSeasonEpisode(seasonEpisode)

    handleUpdateSeasonEpisode(seasonEpisode, stat)

    "Update successful"
  })

  private def getTeamListForSeasonEpisode(seasonEpisode: SeasonEpisode, stat: Statement): Seq[Team] = {
    val seasonId = seasonEpisode.seasonId
    val episodeId = seasonEpisode.episodeId

    withHelpFields(seasonEpisode, stat).roundId.map { rId =>
      val seasonEpisodes = getEpisodesForRound(seasonId, rId, stat)
      val teamIds = new SeasonTeamRoundManager(stat).getTeamIds(seasonId, rId)
      val countThreshold = if (rId == roundIdQuarterFinal) 1 else 0

      def check(teamId: Int): Boolean = (rId == roundIdQuarterFinal &&
        Seq(
          (se: SeasonEpisode) => se.losingTeamId,
          (se: SeasonEpisode) => se.winningTeamId
        ).forall(f =>
          getSeasonEpisodeCountInPreviousEpisodes(episodeId, seasonEpisodes, se => f(se).contains(teamId)) <= 1
        ))
        || getSeasonEpisodeCountInPreviousEpisodes(episodeId, seasonEpisodes,
            se => se.team1Id.contains(teamId) || se.team2Id.contains(teamId)) == 0

      val teamIdsToShow = teamIds.filter(check)

      if (teamIdsToShow.nonEmpty)
        new TeamManager(stat).getList(Some(s"id IN (${teamIdsToShow.mkString(",")})"))
      else
        Seq.empty
    }.getOrElse(Seq.empty)
  }

  private def getSeasonEpisodeTableRow(seasonEpisode: SeasonEpisode, teamList: Seq[Team],
                                       cityList: Seq[City], losingScoreThreshold: Int,
                                       teamIdsRepechage: Seq[Int], episodesQuarterFinal: Seq[SeasonEpisode]): String = {
    val team1 = seasonEpisode.team1Id.flatMap(teamId => teamList.find(_.id == teamId))
    val team2 = seasonEpisode.team2Id.flatMap(teamId => teamList.find(_.id == teamId))

    val cssWinnerAttr1 = if (equalsPure(seasonEpisode.team1Id, seasonEpisode.winningTeamId)) cssAttrWinner else ""
    val cssWinnerAttr2 = if (equalsPure(seasonEpisode.team2Id, seasonEpisode.winningTeamId)) cssAttrWinner else ""

    val isTeam1Losing = equalsPure(seasonEpisode.team1Id, seasonEpisode.losingTeamId)
    val isTeam2Losing = equalsPure(seasonEpisode.team2Id, seasonEpisode.losingTeamId)
    val isFirstRound = seasonEpisode.roundId.contains(roundIdFirstRound)
    val losingScoreNotBelowThreshold = seasonEpisode.losingScore.exists(_ >= losingScoreThreshold)

    val cssLosingScore1 = isFirstRound && losingScoreNotBelowThreshold && isTeam1Losing
    val cssLosingScore2 = isFirstRound && losingScoreNotBelowThreshold && isTeam2Losing
    val cssLosingScoreAttr1 = if (cssLosingScore1) cssAttrLosingScore else ""
    val cssLosingScoreAttr2 = if (cssLosingScore2) cssAttrLosingScore else ""

    val isKO = isKnockedOut(seasonEpisode, losingScoreThreshold, teamIdsRepechage, episodesQuarterFinal)

    val cssKnockedOutAttr1 = if (isKO && isTeam1Losing) cssAttrKnockedOut else ""
    val cssKnockedOutAttr2 = if (isKO && isTeam2Losing) cssAttrKnockedOut else ""

    s"<tr><td$cssWinnerAttr1$cssKnockedOutAttr1>${getTeamDescription(team1, cityList)}</td>" +
      s"<td$cssWinnerAttr2$cssKnockedOutAttr2>${getTeamDescription(team2, cityList)}</td>" +
      s"<td$cssLosingScoreAttr1>${getStringFromOption(seasonEpisode.score1.map(_.toString))}</td>" +
      s"<td$cssLosingScoreAttr2>${getStringFromOption(seasonEpisode.score2.map(_.toString))}</td>" +
      s"<td>${getStringFromOption(seasonEpisode.roundId.flatMap(roundIdNameMap.get))}</td>" +
      "<td><input type=\"button\" value=\"Manage\" " +
      s"onclick=\"goToManageSeasonEpisode(${seasonEpisode.episodeId})\"></td></tr>\n"
  }

  private def getLosingScoreThreshold(seasonEpisodes: Seq[SeasonEpisode]): Int =
    seasonEpisodes
      .map(se => Math.min(se.score1.getOrElse(0), se.score2.getOrElse(0)))
      .sorted
      .drop(seasonEpisodes.length-4)
      .headOption
      .getOrElse(0)

  private def getTeamDescription(maybeTeam: Option[Team], cityList: Seq[City]): String = {
    val cityAddition = getStringFromOption(for {
      team <- maybeTeam
      city <- cityList.find(_.id == team.cityId)
      tn <- team.name
      cn <- city.name if tn != cn
    } yield s" ($cn)")

    getStringFromOption(maybeTeam.flatMap(_.name).map(x => s"$x$cityAddition"))
  }

  private def isKnockedOut(seasonEpisode: SeasonEpisode, losingScoreThreshold: Int,
                           teamIdsRepechage: Seq[Int], episodesQuarterFinal: Seq[SeasonEpisode]): Boolean =
    (for {
      losingTeamId <- seasonEpisode.losingTeamId
      losingScore <- seasonEpisode.losingScore
      roundId <- seasonEpisode.roundId
    } yield
      roundId match {
        case `roundIdFirstRound` => losingScore < losingScoreThreshold ||
          (losingScore == losingScoreThreshold && teamIdsRepechage.length == 4 && !teamIdsRepechage.contains(losingTeamId))
        case `roundIdQuarterFinal` => getSeasonEpisodeCountInPreviousEpisodes(seasonEpisode.episodeId,
          episodesQuarterFinal, _.losingTeamId.contains(losingTeamId)) == 1
        case _ => true
      }).exists(identity)

  private def handleUpdateSeasonEpisode(seasonEpisode: SeasonEpisode, stat: Statement): Unit = {
    val seasonId = seasonEpisode.seasonId
    val episodeId = seasonEpisode.episodeId
    val seasonEpisodeEnriched = withHelpFields(seasonEpisode, stat)
    val maybeRoundId = seasonEpisodeEnriched.roundId
    val maybeWinningTeamId = seasonEpisodeEnriched.winningTeamId

    maybeRoundId.foreach { rId =>
      lazy val episodesForRound = getEpisodesForRound(seasonId, rId, stat)
      lazy val allEpisodesFinished = episodesForRound.forall(_.date.nonEmpty)
      val strManager = SeasonTeamRoundManager(stat)

      def doHandleWinner(teamId: Int) = rId != roundIdQuarterFinal ||
        getSeasonEpisodeCountInPreviousEpisodes(episodeId, episodesForRound, _.winningTeamId.contains(teamId)) == 1

      rId match {
        case `roundIdFirstRound` if allEpisodesFinished =>
          val losingScoreThreshold = getLosingScoreThreshold(episodesForRound)
          val seasonTeamRounds = episodesForRound.collect {
            case se if se.losingScore.exists(_ >= losingScoreThreshold) || se.isLoserInRepechage =>
             se.losingTeamId.map(SeasonTeamRound(seasonId, _, roundIdRepechage))
          }.flatten

          strManager.insertMany(seasonTeamRounds)
        case `roundIdRepechage` if allEpisodesFinished =>
          val teamIdsInRound = strManager.getTeamIds(seasonId, rId)
          val teamIdsInEpisodes = episodesForRound.flatMap(se => Seq(se.team1Id, se.team2Id).flatten)

          val strToDelete = teamIdsInRound.diff(teamIdsInEpisodes).map(SeasonTeamRound(seasonId, _, rId))

          strManager.deleteMany(strToDelete)
        case _ => ()
      }

      for {
        teamId <- maybeWinningTeamId if doHandleWinner(teamId)
        roundIdWinner <- roundIdWinnerMap.get(rId)
        str = SeasonTeamRound(seasonId, teamId, roundIdWinner)
      } strManager.insert(str)
    }
  }

  private def getSeasonEpisodeCountInPreviousEpisodes(episodeId: Int, seasonEpisodes: Seq[SeasonEpisode],
                                                      cond: SeasonEpisode => Boolean): Int =
    seasonEpisodes.takeWhile(_.episodeId != episodeId).count(cond)
}
