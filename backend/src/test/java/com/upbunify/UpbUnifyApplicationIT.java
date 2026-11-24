package com.upbunify;

import com.upbunify.controller.BaseIntegrationTest;
import org.junit.jupiter.api.Test;

/**
 * Pornește tot contextul Spring pe un Postgres din Testcontainers.
 * Verifică și că migrările Flyway se potrivesc cu entitățile (ddl-auto=validate).
 * Necesită Docker pornit.
 */
class UpbUnifyApplicationIT extends BaseIntegrationTest {

	@Test
	void contextLoads() {
	}

}
