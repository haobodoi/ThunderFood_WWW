package vn.edu.iuh.fit.thunderfood.controller;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import vn.edu.iuh.fit.thunderfood.config.SecurityConfig;
import vn.edu.iuh.fit.thunderfood.config.WebConfig;
import vn.edu.iuh.fit.thunderfood.dto.UserDetailsDto;
import vn.edu.iuh.fit.thunderfood.entity.RoleEntity;
import vn.edu.iuh.fit.thunderfood.entity.UserEntity;
import vn.edu.iuh.fit.thunderfood.handler.SecurityHandler;
import vn.edu.iuh.fit.thunderfood.repository.UserRepository;
import vn.edu.iuh.fit.thunderfood.service.AuthService;
import vn.edu.iuh.fit.thunderfood.service.MyUserDetailsService;

@Import({SecurityConfig.class, SecurityHandler.class})
@MockitoBean(types = {AuthService.class, MyUserDetailsService.class, WebConfig.class})
abstract class ControllerWebMvcTestSupport {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    UserRepository users;

    RequestPostProcessor account(long id, String roleCode) {
        var role = new RoleEntity();
        role.setRoleCode(roleCode);
        var account = new UserEntity();
        account.setId(id);
        account.setRole(role);
        account.setEmail("user" + id + "@example.org");
        when(users.findById(id)).thenReturn(Optional.of(account));
        return user(new UserDetailsDto(account));
    }
}
