package ru.sibadi.career;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

@SpringBootApplication
@EnableMethodSecurity
public class App {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    // Пароли хешируются bcrypt
    @Bean PasswordEncoder encoder() { return new BCryptPasswordEncoder(); }

    @Bean UserDetailsService uds(Users users) {
        return email -> users.findByEmail(email)
            .map(u -> org.springframework.security.core.userdetails.User.withUsername(u.email)
                .password(u.password).roles(u.role).disabled(u.blocked).build())
            .orElseThrow(() -> new UsernameNotFoundException(email));
    }

    @Bean AuthenticationManager authManager(AuthenticationConfiguration c) throws Exception { return c.getAuthenticationManager(); }

    @Bean SecurityFilterChain chain(HttpSecurity http) throws Exception {
        var csrfHandler = new CsrfTokenRequestAttributeHandler();
        csrfHandler.setCsrfRequestAttributeName(null); // токен CSRF выдаётся сразу (cookie XSRF-TOKEN)
        return http
            .csrf(c -> c.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse()).csrfTokenRequestHandler(csrfHandler))
            .authorizeHttpRequests(r -> r
                .requestMatchers("/api/auth/**", "/api/me").permitAll()
                .requestMatchers("/api/mod/**").hasRole("MODERATOR")
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll())
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .logout(l -> l.logoutUrl("/api/auth/logout").logoutSuccessHandler((q, s, a) -> s.setStatus(200)))
            // защита от XSS: запрет внешних скриптов
            .headers(h -> h.contentSecurityPolicy(p -> p.policyDirectives("default-src 'self'; style-src 'self' 'unsafe-inline'")))
            .build();
    }

    static AppUser mk(PasswordEncoder e, String email, String name, String role, String pw, String company) {
        var u = new AppUser();
        u.email = email; u.fullName = name; u.role = role; u.password = e.encode(pw); u.company = company;
        u.verified = !role.equals("EMPLOYER");
        return u;
    }

    // Описания и навыки для демо-вакансий (заполняются только пустые)
    @Bean @org.springframework.core.annotation.Order(2) CommandLineRunner fill(Users u, Vacancies v) {
        return x -> {
            var em = u.findByEmail("employer@demo.ru").orElse(null);
            String front = "Frontend-разработчик (стажёр)";
            if (em != null && v.findAll().stream().noneMatch(w -> front.equals(w.title))) {
                var w = new Vacancy();
                w.employer = em; w.title = front; w.industry = "ИТ"; w.city = "Омск"; w.employmentType = "Стажировка";
                w.direction = "Прикладная информатика"; w.status = "APPROVED";
                v.save(w);
            }
            for (var w : v.findAll()) {
                String[] d = switch (String.valueOf(w.title)) {
                    case "Junior AQA-инженер" -> new String[]{"Java, SQL, Git, Тестирование",
                        "Обязанности: проверять веб-приложение, писать тест-кейсы и простые автотесты на Java, оформлять найденные ошибки.\nТребования: основы Java и SQL, внимательность.\nУсловия: наставник, гибкий график под учёбу."};
                    case "Java-разработчик (стажёр)" -> new String[]{"Java, Spring, SQL, Git",
                        "Обязанности: дорабатывать серверную часть на Java и Spring, писать запросы к базе данных, исправлять ошибки.\nТребования: ООП, базовые знания Java и SQL.\nУсловия: наставник, разбор кода, гибкий график."};
                    case "Frontend-разработчик (стажёр)" -> new String[]{"JavaScript, React, HTML, CSS, Git",
                        "Обязанности: верстать страницы и делать компоненты на React, подключать их к серверу.\nТребования: HTML, CSS, основы JavaScript.\nУсловия: наставник, гибкий график под учёбу."};
                    default -> null;
                };
                if (d == null) continue;
                if (w.skills == null || w.skills.isBlank()) w.skills = d[0];
                if (w.description == null || w.description.isBlank() || w.description.equals("Описание вакансии")) w.description = d[1];
                v.save(w);
            }
        };
    }

    // Демо-данные при первом запуске
    @Bean @org.springframework.core.annotation.Order(1) CommandLineRunner seed(Users u, Vacancies v, PasswordEncoder e) {
        return x -> {
            if (u.count() > 0) return;
            u.save(mk(e, "moderator@sibadi.ru", "Сотрудник Центра карьеры", "MODERATOR", "Moder123!", null));
            var em = mk(e, "employer@demo.ru", "Иван Петров", "EMPLOYER", "Employer123!", "ООО «Демо»");
            em.verified = true; u.save(em);
            var st = mk(e, "student@sibadi.ru", "Студент Демо", "STUDENT", "Student123!", null);
            st.faculty = "Прикладная информатика"; st.resume = "Образование: СибАДИ, прикладная информатика. Навыки: Java, SQL.";
            u.save(st);
            for (String[] t : new String[][]{{"Junior AQA-инженер", "ИТ"}, {"Java-разработчик (стажёр)", "ИТ"}}) {
                var w = new Vacancy();
                w.employer = em; w.title = t[0]; w.industry = t[1]; w.city = "Омск"; w.employmentType = "Стажировка";
                w.direction = "Прикладная информатика"; w.description = "Описание вакансии"; w.status = "APPROVED";
                v.save(w);
            }
        };
    }
}
