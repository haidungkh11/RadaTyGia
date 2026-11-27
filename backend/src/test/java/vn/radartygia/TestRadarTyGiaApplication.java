package vn.radartygia;

import org.springframework.boot.SpringApplication;

public class TestRadarTyGiaApplication {

	public static void main(String[] args) {
		SpringApplication.from(RadarTyGiaApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
