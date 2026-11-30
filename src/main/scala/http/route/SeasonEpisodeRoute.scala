package http.route

import RouteUtil.getStandardRoute
import http.html.SeasonEpisodeHtmlBuilder
import org.apache.pekko.http.scaladsl.server.Directives.*
import org.apache.pekko.http.scaladsl.server.Route

object SeasonEpisodeRoute {
  val route: Route = concat(
    path("seasonepisode" / "portal") {
      parameters("sid") { sid =>
        getStandardRoute(SeasonEpisodeHtmlBuilder.getHtmlSeasonEpisodePortal(sid.toInt))
      }
    },
    path("seasonepisode" / "insert") {
      parameters("sid") { sid =>
        getStandardRoute(SeasonEpisodeHtmlBuilder.getResultInsertSeasonEpisodes(sid.toInt))
      }
    },
    path("seasonepisode" / "manage") {
      parameters("sid", "eid") { (sid, eid) =>
        getStandardRoute(SeasonEpisodeHtmlBuilder.getHtmlManageSeasonEpisode(sid.toInt, eid.toInt))
      }
    },
    path("seasonepisode" / "update") {
      parameters("sid", "eid", "t1id".?, "t2id".?, "s1".?, "s2".?, "dt".?, "t1w", "lr") { 
        (sid, eid, t1id, t2id, s1, s2, dt, t1w, lr) =>
        getStandardRoute(SeasonEpisodeHtmlBuilder.getResultUpdateSeasonEpisode(sid.toInt, eid.toInt,
          t1id.map(_.toInt), t2id.map(_.toInt), s1.map(_.toInt), s2.map(_.toInt), dt, t1w.toBoolean, lr.toBoolean))
      }
    },
    path("seasonepisode" / "table") {
      parameters("sid") { sid =>
        getStandardRoute(SeasonEpisodeHtmlBuilder.getSeasonEpisodeTableRows(sid.toInt))
      }
    }
  )
}
