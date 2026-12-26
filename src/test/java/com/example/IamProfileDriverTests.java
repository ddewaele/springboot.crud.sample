package com.example;

import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.Test;

/**
 * The "iam" profile names its JDBC driver in configuration only, so nothing fails at compile time
 * when the driver is missing from the build. These tests fail the build instead of the deployment.
 */
public class IamProfileDriverTests {

	@Test
	public void awsJdbcWrapperDriverIsOnTheClasspath() {
		assertThatCode(() -> Class.forName("software.amazon.jdbc.Driver")).doesNotThrowAnyException();
	}

	@Test
	public void awsSdkUsedForIamTokensIsOnTheClasspath() {
		assertThatCode(() -> Class.forName("software.amazon.awssdk.services.rds.RdsUtilities"))
				.doesNotThrowAnyException();
	}

}
