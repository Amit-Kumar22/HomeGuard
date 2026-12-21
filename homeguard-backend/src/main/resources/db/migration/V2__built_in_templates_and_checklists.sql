-- Intervals are reminder defaults only. They are not safe operating durations.
INSERT INTO activity_templates (household_id, code, title, default_interval_min, priority, created_at, updated_at) VALUES
  (NULL, 'MILK_ON_GAS', 'Milk on Gas', 5, 'HIGH', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
  (NULL, 'TEA_ON_GAS', 'Tea on Gas', 5, 'HIGH', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
  (NULL, 'FOOD_ON_GAS', 'Food on Gas', 5, 'HIGH', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
  (NULL, 'GEYSER_ON', 'Geyser ON', 15, 'HIGH', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
  (NULL, 'IRON_ON', 'Iron ON', 10, 'HIGH', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
  (NULL, 'WASHING_MACHINE', 'Washing Machine', 45, 'NORMAL', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
  (NULL, 'HEATER_ON', 'Heater ON', 10, 'HIGH', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
  (NULL, 'CUSTOM', 'Custom Activity', 10, 'NORMAL', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6));

INSERT INTO checklists (household_id, type, title, created_at, updated_at) VALUES
  (NULL, 'NIGHT', 'Night Safety Checklist', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
  (NULL, 'LEAVING', 'Leaving Home Checklist', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
  (NULL, 'VACATION', 'Vacation Checklist', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6));

INSERT INTO checklist_items (checklist_id, text, position, created_at, updated_at)
SELECT c.id, i.text, i.position, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM checklists c
JOIN (
  SELECT 'NIGHT' AS type, 1 AS position, 'Physically verify all gas stove knobs are OFF' AS text
  UNION ALL SELECT 'NIGHT', 2, 'Verify LPG regulator position according to your household setup'
  UNION ALL SELECT 'NIGHT', 3, 'Confirm no cooking is left unattended'
  UNION ALL SELECT 'NIGHT', 4, 'Verify geyser is OFF'
  UNION ALL SELECT 'NIGHT', 5, 'Verify iron is OFF'
  UNION ALL SELECT 'NIGHT', 6, 'Verify heater is OFF'
  UNION ALL SELECT 'NIGHT', 7, 'Switch off unnecessary electrical appliances'
  UNION ALL SELECT 'NIGHT', 8, 'Check water taps'
  UNION ALL SELECT 'NIGHT', 9, 'Check windows'
  UNION ALL SELECT 'NIGHT', 10, 'Check main door'
  UNION ALL SELECT 'NIGHT', 11, 'Confirm home security'
  UNION ALL SELECT 'LEAVING', 1, 'Check gas stove physically'
  UNION ALL SELECT 'LEAVING', 2, 'Check LPG regulator'
  UNION ALL SELECT 'LEAVING', 3, 'Turn off geyser'
  UNION ALL SELECT 'LEAVING', 4, 'Turn off iron'
  UNION ALL SELECT 'LEAVING', 5, 'Turn off heater'
  UNION ALL SELECT 'LEAVING', 6, 'Check unnecessary electrical appliances'
  UNION ALL SELECT 'LEAVING', 7, 'Check water taps'
  UNION ALL SELECT 'LEAVING', 8, 'Close windows'
  UNION ALL SELECT 'LEAVING', 9, 'Lock doors'
  UNION ALL SELECT 'LEAVING', 10, 'Verify the house is secured'
  UNION ALL SELECT 'VACATION', 1, 'Verify cooking appliances'
  UNION ALL SELECT 'VACATION', 2, 'Check gas regulator'
  UNION ALL SELECT 'VACATION', 3, 'Turn off unnecessary electrical appliances'
  UNION ALL SELECT 'VACATION', 4, 'Verify water taps'
  UNION ALL SELECT 'VACATION', 5, 'Secure doors and windows'
  UNION ALL SELECT 'VACATION', 6, 'Arrange necessary household responsibilities'
  UNION ALL SELECT 'VACATION', 7, 'Confirm refrigerator requirements before disconnecting any power'
  UNION ALL SELECT 'VACATION', 8, 'Confirm emergency contact details'
) i ON i.type = c.type
WHERE c.household_id IS NULL;
