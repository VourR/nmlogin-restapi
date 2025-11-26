package com.example.nmlogin;

import com.example.nmlogin.service.AuthService;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import lombok.RequiredArgsConstructor;

@SpringBootApplication
@EnableScheduling
@RequiredArgsConstructor
public class NmloginApplication {

	public static void main(String[] args) {
		SpringApplication.run(NmloginApplication.class, args);
		System.out.println("""
            
            ╔═══════════════════════════════════════════════════════╗
            ║   Network Monitoring Login Service                    ║
            ║   Running on: http://localhost:8080/api               ║
            ║   Database: snmp_monitor                              ║
            ║   Default Login: admin / admin123                     ║
            ╚═══════════════════════════════════════════════════════╝
            """);
	}

	@Bean
	public SessionCleanupTask sessionCleanupTask(AuthService authService) {
		return new SessionCleanupTask(authService);
	}

	@RequiredArgsConstructor
	static class SessionCleanupTask {
		private final AuthService authService;

		@Scheduled(fixedRate = 3600000) // Every hour
		public void cleanExpiredSessions() {
			authService.cleanExpiredSessions();
			System.out.println("[" + java.time.LocalDateTime.now() + "] Cleaned expired sessions");
		}
	}
}