package org.enggis.fuelcast.service.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Brings data saved by the first versions of the staff portal up to date. Hibernate adds new columns but does not
 * change existing values, checks or NOT NULL. Every statement is safe to run again; remove this class once all databases
 * have started with it.
 */
@Component
@Order(0)
@RequiredArgsConstructor
public class FuelTestingUpgrade implements CommandLineRunner {

    private final JdbcTemplate jdbc;

    @Override
    public void run(String... args) {
        // Hibernate created these checks with the old names, and MySQL would refuse the new ones.
        jdbc.queryForList("""
                SELECT constraint_name FROM information_schema.check_constraints
                WHERE constraint_schema = DATABASE() AND check_clause LIKE '%WITHIN_LIMIT%'""", String.class)
                .forEach(check -> jdbc.execute("ALTER TABLE fuel_testing_records DROP CHECK `" + check + "`"));
        jdbc.queryForList("""
                SELECT constraint_name FROM information_schema.check_constraints
                WHERE constraint_schema = DATABASE() AND check_clause LIKE '%FUEL_TESTING_RETURN%'
                  AND check_clause NOT LIKE '%EVAPORATION_LOSS%'""", String.class)
                .forEach(check -> jdbc.execute("ALTER TABLE inventory_ledger_entries DROP CHECK `" + check + "`"));
        jdbc.update("UPDATE fuel_testing_records SET review_status = 'APPROVED' WHERE review_status = 'WITHIN_LIMIT'");
        jdbc.update("""
                UPDATE fuel_testing_records SET review_status = 'FLAGGED_EXCESS'
                WHERE review_status IN ('PENDING_REVIEW', 'REJECTED') AND excess_liters > 0""");
        jdbc.update("UPDATE operational_alerts SET category = 'EXCESS_TESTING' WHERE category = 'FUEL_TESTING'");
        jdbc.update("""
                UPDATE fuel_testing_records SET tank_id =
                    (SELECT p.tank_id FROM dispensing_points p WHERE p.id = fuel_testing_records.dispensing_point_id)
                WHERE tank_id IS NULL""");
        for (String column : new String[] {"before_image_url", "after_image_url"}) {
            Integer required = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.columns
                    WHERE table_schema = DATABASE() AND table_name = 'fuel_testing_records'
                      AND column_name = ? AND is_nullable = 'NO'""", Integer.class, column);
            if (required != null && required > 0) {
                jdbc.execute("ALTER TABLE fuel_testing_records MODIFY " + column + " VARCHAR(500) NULL");
            }
        }
    }
}
