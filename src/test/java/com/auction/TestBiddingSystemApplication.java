package com.auction;

import org.springframework.boot.SpringApplication;

public class TestBiddingSystemApplication {

	public static void main(String[] args) {
		SpringApplication.from(BiddingSystemApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
