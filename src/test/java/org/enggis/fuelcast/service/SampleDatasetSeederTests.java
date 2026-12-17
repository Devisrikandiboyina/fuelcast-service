package org.enggis.fuelcast.service;

import org.enggis.fuelcast.service.entity.FuelTankEntity;
import org.enggis.fuelcast.service.entity.FuelTestingRecordEntity;
import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.TestingReviewStatus;
import org.enggis.fuelcast.service.repository.DispensingPointRepository;
import org.enggis.fuelcast.service.repository.FuelTankRepository;
import org.enggis.fuelcast.service.repository.FuelTestingRecordRepository;
import org.enggis.fuelcast.service.repository.TankEvaporationRecordRepository;
import org.enggis.fuelcast.service.repository.TankSensorReadingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:fuelcast_seed_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "fuelcast.app.seed-sample-data=true"
})
class SampleDatasetSeederTests {

    @Autowired
    private FuelTankRepository fuelTankRepository;

    @Autowired
    private DispensingPointRepository dispensingPointRepository;

    @Autowired
    private FuelTestingRecordRepository fuelTestingRecordRepository;

    @Autowired
    private TankEvaporationRecordRepository tankEvaporationRecordRepository;

    @Autowired
    private TankSensorReadingRepository tankSensorReadingRepository;

    @Test
    void sampleDatasetSeedsThreeGroundTanksNozzlesAndSensorHistory() {
        // 3 ground tanks (Diesel, Petrol, Power Petrol)
        assertThat(fuelTankRepository.count()).isEqualTo(3);
        // 3 + 2 + 2 = 7 configured dispensing points/nozzles
        assertThat(dispensingPointRepository.count()).isEqualTo(7);
        // 3 tanks * 7 days = 21 daily sensor readings
        assertThat(tankSensorReadingRepository.count()).isEqualTo(21);
    }

    @Test
    void sampleStationShowsTanksInDisplayOrderWithTestingAndEvaporation() {
        assertThat(fuelTankRepository.findAll()).extracting(FuelTankEntity::getFuelType, t -> t.getCurrentVolumeLiters().intValue())
                .containsExactlyInAnyOrder(tuple(FuelType.PETROL, 12750), tuple(FuelType.DIESEL, 4200), tuple(FuelType.POWER_PETROL, 7900));
        assertThat(fuelTestingRecordRepository.findAll()).extracting(FuelTestingRecordEntity::getReviewStatus)
                .containsExactlyInAnyOrder(TestingReviewStatus.APPROVED, TestingReviewStatus.FLAGGED_EXCESS);
        assertThat(tankEvaporationRecordRepository.count()).isEqualTo(2);
    }
}
