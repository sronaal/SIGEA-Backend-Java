-- V904: free budget room in the local seed (profile `local` only).
-- V902/V903 leave every teaching assignment at a full 100 % of active assessments, so the single
-- 100 % budget enforced by WeightBudgetService (shared by assessments and weighted activities
-- across all terms) has no room left to exercise the create-assessment / create-activity flow in
-- a local QA session.
-- Every assignment is scaled to 70 % of its previous total while keeping the proportions inside
-- the assignment, so each weighted average keeps the same value; only the active sum drops to
-- 70 %, which leaves 30 % of budget to add new assessments or activities from the UI.
-- With the remaining weight ungraded the averages read as PROVISIONAL, which is exactly what the
-- manual QA then completes by grading the new items.

-- Matemáticas 8A (V903 left 50 + 50).
UPDATE evaluaciones SET ponderacion = 35 WHERE id IN (1, 2);

-- Lengua Castellana 8A (V903 left a single assessment at 100).
UPDATE evaluaciones SET ponderacion = 70 WHERE id = 3;

-- Period-4 assignments seeded by V902 as 40 + 30 + 30, scaled to 28 + 21 + 21 = 70.
UPDATE evaluaciones SET ponderacion = 28
 WHERE id IN (101, 104, 107, 110, 113, 116, 119, 122);
UPDATE evaluaciones SET ponderacion = 21
 WHERE id IN (102, 103, 105, 106, 108, 109, 111, 112, 114, 115, 117, 118, 120, 121, 123, 124);
