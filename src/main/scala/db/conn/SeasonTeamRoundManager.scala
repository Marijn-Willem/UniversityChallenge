package db.conn

import db.model.Model.SeasonTeamRound

import java.sql.Statement
import scala.collection.mutable.ArrayBuffer

class SeasonTeamRoundManager(stat: Statement) {
  def insert(seasonTeamRound: SeasonTeamRound): Unit = insertMany(Seq(seasonTeamRound))

  def insertMany(seasonTeamRounds: Seq[SeasonTeamRound]): Unit =
    if (seasonTeamRounds.nonEmpty) {
      val valueString = seasonTeamRounds.map(str => s"(${str.seasonId}, ${str.teamId}, ${str.roundId})")
        .mkString(", ")

      stat.execute(s"INSERT INTO seasonteamround (seasonid, teamid, roundid) VALUES $valueString ON CONFLICT DO NOTHING")
    }

  def deleteMany(seasonTeamRounds: Seq[SeasonTeamRound]): Unit =
    if (seasonTeamRounds.nonEmpty) {
      val valueString = seasonTeamRounds.map(str =>
        s"(seasonid = ${str.seasonId} AND teamid = ${str.teamId} AND roundid = ${str.roundId})"
      ).mkString(" OR ")

      stat.execute(s"DELETE FROM seasonteamround WHERE $valueString")
    }

  def getTeamIds(seasonId: Int, roundId: Int): Seq[Int] = {
    val ab = ArrayBuffer.empty[Int]
    val rs = stat.executeQuery(s"SELECT teamid FROM seasonteamround WHERE seasonid = $seasonId AND roundid = $roundId")
    while (rs.next())
      ab.append(rs.getInt("teamid"))

    ab.toSeq
  }
}
