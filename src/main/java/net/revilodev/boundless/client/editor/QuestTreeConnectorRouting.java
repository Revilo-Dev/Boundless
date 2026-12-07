package net.revilodev.boundless.client.editor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class QuestTreeConnectorRouting {
   private static final int MAX_RASTER_STEPS = 4096;
   private static final int DETAILED_MAX_NODES = 128;
   private static final int DETAILED_MAX_EDGES = 256;
   private static final int NODE_SIZE = 32;
   private static final int GRID_SIZE = 16;

   private QuestTreeConnectorRouting() {
   }

   public static List<QuestTreeConnectorRouting.RoutedEdge> route(List<QuestTreeConnectorRouting.Node> nodes, List<QuestTreeConnectorRouting.Edge> edges) {
      List<QuestTreeConnectorRouting.Node> safeNodes = nodes == null ? List.of() : nodes;
      List<QuestTreeConnectorRouting.Edge> safeEdges = edges == null ? List.of() : edges;
      Map<String, QuestTreeConnectorRouting.Node> nodesById = new HashMap<>();

      for (QuestTreeConnectorRouting.Node node : safeNodes) {
         if (node != null && node.id != null && !node.id.isBlank()) {
            nodesById.put(node.id, node);
         }
      }

      List<QuestTreeConnectorRouting.RoutedEdge> result = new ArrayList<>();
      List<QuestTreeConnectorRouting.Route> routed = new ArrayList<>();

      for (QuestTreeConnectorRouting.Edge edge : safeEdges) {
         if (edge != null) {
            QuestTreeConnectorRouting.Node from = nodesById.get(edge.fromId);
            QuestTreeConnectorRouting.Node to = nodesById.get(edge.toId);
            if (from != null && to != null) {
               boolean detailed = safeNodes.size() <= 128 && result.size() < 256;
               QuestTreeConnectorRouting.Route route = detailed ? detailedRoute(from, to, safeNodes, routed) : simpleRoute(from, to);
               result.add(new QuestTreeConnectorRouting.RoutedEdge(edge, route.points));
               if (detailed) {
                  routed.add(route);
               }
            }
         }
      }

      return List.copyOf(result);
   }

   private static QuestTreeConnectorRouting.Route detailedRoute(
      QuestTreeConnectorRouting.Node from,
      QuestTreeConnectorRouting.Node to,
      List<QuestTreeConnectorRouting.Node> nodes,
      List<QuestTreeConnectorRouting.Route> routed
   ) {
      int x1 = from.x + 16;
      int y1 = from.y + 16;
      int x2 = to.x + 16;
      int y2 = to.y + 16;
      List<QuestTreeConnectorRouting.Route> candidates = new ArrayList<>();
      candidates.add(route(new QuestTreeConnectorRouting.Point(x1, y1), new QuestTreeConnectorRouting.Point(x2, y2)));
      candidates.add(
         route(new QuestTreeConnectorRouting.Point(x1, y1), new QuestTreeConnectorRouting.Point(x2, y1), new QuestTreeConnectorRouting.Point(x2, y2))
      );
      candidates.add(
         route(new QuestTreeConnectorRouting.Point(x1, y1), new QuestTreeConnectorRouting.Point(x1, y2), new QuestTreeConnectorRouting.Point(x2, y2))
      );
      int middleX = Math.round((x1 + x2) / 2.0F / 16.0F) * 16;
      int middleY = Math.round((y1 + y2) / 2.0F / 16.0F) * 16;
      int[] offsets = new int[]{0, 16, -16, 32, -32, 48, -48, 64, -64};

      for (int offset : offsets) {
         int bendX = middleX + offset;
         candidates.add(
            route(
               new QuestTreeConnectorRouting.Point(x1, y1),
               new QuestTreeConnectorRouting.Point(bendX, y1),
               new QuestTreeConnectorRouting.Point(bendX, y2),
               new QuestTreeConnectorRouting.Point(x2, y2)
            )
         );
         int bendY = middleY + offset;
         candidates.add(
            route(
               new QuestTreeConnectorRouting.Point(x1, y1),
               new QuestTreeConnectorRouting.Point(x1, bendY),
               new QuestTreeConnectorRouting.Point(x2, bendY),
               new QuestTreeConnectorRouting.Point(x2, y2)
            )
         );
      }

      QuestTreeConnectorRouting.Route best = candidates.get(0);
      long bestScore = Long.MAX_VALUE;

      for (QuestTreeConnectorRouting.Route candidate : candidates) {
         long score = score(candidate, from, to, nodes, routed);
         if (score < bestScore) {
            best = candidate;
            bestScore = score;
         }
      }

      return best;
   }

   private static QuestTreeConnectorRouting.Route simpleRoute(QuestTreeConnectorRouting.Node from, QuestTreeConnectorRouting.Node to) {
      int x1 = from.x + 16;
      int y1 = from.y + 16;
      int x2 = to.x + 16;
      int y2 = to.y + 16;
      int middleX = Math.round((x1 + x2) / 2.0F / 16.0F) * 16;
      return route(
         new QuestTreeConnectorRouting.Point(x1, y1),
         new QuestTreeConnectorRouting.Point(middleX, y1),
         new QuestTreeConnectorRouting.Point(middleX, y2),
         new QuestTreeConnectorRouting.Point(x2, y2)
      );
   }

   private static QuestTreeConnectorRouting.Route route(QuestTreeConnectorRouting.Point... rawPoints) {
      List<QuestTreeConnectorRouting.Point> points = new ArrayList<>();

      for (QuestTreeConnectorRouting.Point point : rawPoints) {
         if (point != null && (points.isEmpty() || !points.get(points.size() - 1).equals(point))) {
            points.add(point);
         }
      }

      return new QuestTreeConnectorRouting.Route(List.copyOf(points), pixels(points));
   }

   private static long score(
      QuestTreeConnectorRouting.Route candidate,
      QuestTreeConnectorRouting.Node from,
      QuestTreeConnectorRouting.Node to,
      List<QuestTreeConnectorRouting.Node> nodes,
      List<QuestTreeConnectorRouting.Route> routed
   ) {
      long score = Math.max(0, candidate.points.size() - 2) * 12L;

      for (int index = 1; index < candidate.points.size(); index++) {
         QuestTreeConnectorRouting.Point start = candidate.points.get(index - 1);
         QuestTreeConnectorRouting.Point end = candidate.points.get(index);
         score += Math.abs(end.x - start.x) + Math.abs(end.y - start.y);
      }

      for (QuestTreeConnectorRouting.Node node : nodes) {
         if (node != from && node != to) {
            int left = node.x - 4;
            int top = node.y - 4;
            int right = left + 32 + 8;
            int bottom = top + 32 + 8;

            for (long packed : candidate.pixels) {
               int x = (int)(packed >> 32);
               int y = (int)packed;
               if (x >= left && x <= right && y >= top && y <= bottom) {
                  score += 8000L;
               }
            }
         }
      }

      for (QuestTreeConnectorRouting.Route existing : routed) {
         for (long packed : candidate.pixels) {
            int x = (int)(packed >> 32);
            int y = (int)packed;
            if (!nearEndpoint(x, y, candidate) && !nearEndpoint(x, y, existing)) {
               if (existing.pixels.contains(packed)) {
                  score += 2000L;
               } else {
                  for (int offsetX = -2; offsetX <= 2; offsetX++) {
                     for (int offsetY = -2; offsetY <= 2; offsetY++) {
                        if (existing.pixels.contains(pack(x + offsetX, y + offsetY))) {
                           score += 20L;
                        }
                     }
                  }
               }
            }
         }
      }

      return score;
   }

   private static boolean nearEndpoint(int x, int y, QuestTreeConnectorRouting.Route route) {
      if (route.points.isEmpty()) {
         return false;
      }

      QuestTreeConnectorRouting.Point first = route.points.get(0);
      QuestTreeConnectorRouting.Point last = route.points.get(route.points.size() - 1);
      int radius = 20;
      return Math.abs(x - first.x) <= radius && Math.abs(y - first.y) <= radius || Math.abs(x - last.x) <= radius && Math.abs(y - last.y) <= radius;
   }

   private static Set<Long> pixels(List<QuestTreeConnectorRouting.Point> points) {
      Set<Long> pixels = new HashSet<>();

      for (int index = 1; index < points.size(); index++) {
         raster(points.get(index - 1), points.get(index), pixels);
      }

      return pixels;
   }

   private static void raster(QuestTreeConnectorRouting.Point start, QuestTreeConnectorRouting.Point end, Set<Long> pixels) {
      int x1 = start.x;
      int y1 = start.y;
      int x2 = end.x;
      int y2 = end.y;
      int distance = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
      if (distance <= 4096) {
         int dx = Math.abs(x2 - x1);
         int stepX = x1 < x2 ? 1 : -1;
         int dy = -Math.abs(y2 - y1);
         int stepY = y1 < y2 ? 1 : -1;
         int error = dx + dy;

         while (true) {
            pixels.add(pack(x1, y1));
            if (x1 == x2 && y1 == y2) {
               return;
            }

            int twice = error * 2;
            if (twice >= dy) {
               error += dy;
               x1 += stepX;
            }

            if (twice <= dx) {
               error += dx;
               y1 += stepY;
            }
         }
      } else {
         for (int step = 0; step <= 4096; step++) {
            double progress = step / 4096.0;
            pixels.add(pack((int)Math.round(x1 + (x2 - x1) * progress), (int)Math.round(y1 + (y2 - y1) * progress)));
         }
      }
   }

   private static long pack(int x, int y) {
      return (long)x << 32 | y & 4294967295L;
   }

   public record Edge(String fromId, String toId) {
   }

   public record Node(String id, int x, int y) {
   }

   public record Point(int x, int y) {
   }

   private record Route(List<QuestTreeConnectorRouting.Point> points, Set<Long> pixels) {
   }

   public record RoutedEdge(QuestTreeConnectorRouting.Edge edge, List<QuestTreeConnectorRouting.Point> points) {
   }
}
