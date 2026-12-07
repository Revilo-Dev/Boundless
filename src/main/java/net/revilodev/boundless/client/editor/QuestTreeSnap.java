package net.revilodev.boundless.client.editor;

import java.util.List;

final class QuestTreeSnap {
   private static final int SNAP_DISTANCE = 4;

   private QuestTreeSnap() {
   }

   static QuestTreeSnap.Position snap(int rawX, int rawY, List<QuestTreeSnap.Position> anchors) {
      QuestTreeSnap.Position best = new QuestTreeSnap.Position(rawX, rawY);
      int bestDistance = 17;
      if (anchors == null) {
         return best;
      }

      for (QuestTreeSnap.Position anchor : anchors) {
         if (anchor != null) {
            QuestTreeSnap.Position candidate = closer(best, rawX, rawY, new QuestTreeSnap.Position(anchor.x, rawY), bestDistance);
            if (candidate != best) {
               best = candidate;
               bestDistance = distanceSquared(rawX, rawY, best);
            }

            candidate = closer(best, rawX, rawY, new QuestTreeSnap.Position(rawX, anchor.y), bestDistance);
            if (candidate != best) {
               best = candidate;
               bestDistance = distanceSquared(rawX, rawY, best);
            }

            int positiveX = Math.round((rawX + rawY + anchor.x - anchor.y) / 2.0F);
            QuestTreeSnap.Position positiveDiagonal = new QuestTreeSnap.Position(positiveX, positiveX - anchor.x + anchor.y);
            candidate = closer(best, rawX, rawY, positiveDiagonal, bestDistance);
            if (candidate != best) {
               best = candidate;
               bestDistance = distanceSquared(rawX, rawY, best);
            }

            int negativeX = Math.round((rawX - rawY + anchor.x + anchor.y) / 2.0F);
            QuestTreeSnap.Position negativeDiagonal = new QuestTreeSnap.Position(negativeX, anchor.x + anchor.y - negativeX);
            candidate = closer(best, rawX, rawY, negativeDiagonal, bestDistance);
            if (candidate != best) {
               best = candidate;
               bestDistance = distanceSquared(rawX, rawY, best);
            }
         }
      }

      return best;
   }

   private static QuestTreeSnap.Position closer(QuestTreeSnap.Position current, int rawX, int rawY, QuestTreeSnap.Position candidate, int bestDistance) {
      int xDistance = Math.abs(candidate.x - rawX);
      int yDistance = Math.abs(candidate.y - rawY);
      if (xDistance <= 4 && yDistance <= 4) {
         int distance = distanceSquared(rawX, rawY, candidate);
         return distance < bestDistance ? candidate : current;
      } else {
         return current;
      }
   }

   private static int distanceSquared(int rawX, int rawY, QuestTreeSnap.Position position) {
      int xDistance = position.x - rawX;
      int yDistance = position.y - rawY;
      return xDistance * xDistance + yDistance * yDistance;
   }

   record Position(int x, int y) {
   }
}
