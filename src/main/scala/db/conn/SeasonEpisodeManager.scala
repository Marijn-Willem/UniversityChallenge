package db.conn

import db.model.Model.SeasonEpisode
import util.StringUtil.getStringFromOption
import util.LocalDateUtil

import java.sql.{ResultSet, Statement}
import java.time.LocalDate
import scala.collection.mutable.ArrayBuffer

class SeasonEpisodeManager(stat: Statement) {
  def getSeasonEpisode(seasonId: Int, episodeId: Int): Option[SeasonEpisode] = {
    val rs = getResultSet(seasonId, Some(episodeId))

    if (rs.next())
      Some(getSeasonEpisodeFromResultSet(rs))
    else
      None
  }

  def getList(seasonId: Int): Seq[SeasonEpisode] = {
    val rs = getResultSet(seasonId, None)

    val ab = ArrayBuffer.empty[SeasonEpisode]

    while (rs.next())
      ab.append(getSeasonEpisodeFromResultSet(rs))
    
    ab.toSeq
  }

  def insertEpisodes(seasonId: Int): Boolean = {
    val doInsert = !stat.executeQuery(s"SELECT 1 FROM seasonepisode WHERE seasonid = $seasonId").next()

    if (doInsert)
      stat.execute(s"INSERT INTO seasonepisode (seasonid, episodeid, isteam1win, isloserinrepechage) " + 
        s"SELECT $seasonId, id, FALSE, FALSE FROM episode")

    doInsert
  }

  def updateSeasonEpisode(seasonEpisode: SeasonEpisode): Unit =
    stat.execute(s"UPDATE seasonepisode SET team1id = ${getStringForIntUpdate(seasonEpisode.team1Id)}, " +
    s"team2id = ${getStringForIntUpdate(seasonEpisode.team2Id)}, " +
    s"score1 = ${getStringForIntUpdate(seasonEpisode.score1)}, " +
    s"score2 = ${getStringForIntUpdate(seasonEpisode.score2)}, " +
    s"date = ${getStringForLocalDateUpdate(seasonEpisode.date)}, " +
    s"isteam1win = ${getStringForBooleanUpdate(seasonEpisode.isTeam1Win)}, " +
    s"isloserinrepechage = ${getStringForBooleanUpdate(seasonEpisode.isLoserInRepechage)} " +
    s"WHERE seasonid = ${seasonEpisode.seasonId} AND episodeid = ${seasonEpisode.episodeId}")

  private def getResultSet(seasonId: Int, episodeId: Option[Int]): ResultSet =
    stat.executeQuery(
      s"""
        SELECT se.seasonid, se.episodeid, se.team1id, se.team2id, se.score1, se.score2, se.\"date\",
         se.isteam1win, se.isloserinrepechage, e.roundid,
         ${getSelectForHelpField("team1id", "team2id", "winningteamid")},
         ${getSelectForHelpField("team2id", "team1id", "losingteamid")},
         ${getSelectForHelpField("score2", "score1", "losingscore")}
         FROM seasonepisode se JOIN episode e ON se.episodeid = e.id
         WHERE se.seasonid = $seasonId${getStringFromOption(episodeId.map(id => s" AND se.episodeid = $id"))}
        """.stripMargin
    )

  private def getSeasonEpisodeFromResultSet(rs: ResultSet): SeasonEpisode =
    SeasonEpisode(
      rs.getInt("seasonid"),
      rs.getInt("episodeid"),
      getOptionalIntFromResultSet(rs, "team1id"),
      getOptionalIntFromResultSet(rs, "team2id"),
      getOptionalIntFromResultSet(rs, "score1"),
      getOptionalIntFromResultSet(rs, "score2"),
      Option(rs.getDate("date")).map(_.toLocalDate),
      rs.getBoolean("isteam1win"),
      rs.getBoolean("isloserinrepechage"),
      rs.getInt("roundid"),
      getOptionalIntFromResultSet(rs, "winningteamid"),
      getOptionalIntFromResultSet(rs, "losingteamid"),
      getOptionalIntFromResultSet(rs, "losingscore")
    )

  private def getSelectForHelpField(colTeam1Win: String, colTeam2Win: String, alias: String): String =
    s"CASE WHEN se.\"date\" IS NOT NULL THEN CASE WHEN se.isteam1win THEN se.$colTeam1Win ELSE se.$colTeam2Win END END $alias"

  private def getOptionalIntFromResultSet(rs: ResultSet, colName: String): Option[Int] =
    Option(rs.getInt(colName)).filterNot(_ => rs.wasNull())

  private def getStringForIntUpdate(maybeInt: Option[Int]): String =
    getStringFromOption(maybeInt.map(_.toString), "NULL::integer")

  private def getStringForLocalDateUpdate(maybeLocalDate: Option[LocalDate]): String =
    getStringFromOption(maybeLocalDate.map(ld => s"'${LocalDateUtil.toDelimitedString(ld, "-")}'"), "NULL::date")
    
  private def getStringForBooleanUpdate(b: Boolean): String = b.toString.toUpperCase
}
