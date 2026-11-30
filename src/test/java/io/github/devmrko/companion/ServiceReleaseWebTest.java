package io.github.devmrko.companion;

import io.github.devmrko.companion.domain.Models.Connection;
import io.github.devmrko.companion.domain.ServiceReleases.*;
import io.github.devmrko.companion.port.OkeDeploymentSetup;
import io.github.devmrko.companion.service.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties="companion.data-dir=${java.io.tmpdir}/companion-service-release-web")
@ActiveProfiles("demo") @AutoConfigureMockMvc
class ServiceReleaseWebTest {
    @Autowired MockMvc mvc;
    @MockitoBean OperatingServices services;
    @MockitoBean ServiceReleaseAutomation automation;
    final Connection connection=new Connection("DEMO","demo-tenancy","demo-user","ap-seoul-1","test",false);
    final UsernamePasswordAuthenticationToken operator=UsernamePasswordAuthenticationToken.authenticated(connection,null,List.of(new SimpleGrantedAuthority("ROLE_OPERATOR")));
    MockHttpSession session(){var s=new MockHttpSession();s.setAttribute("scopeLoaded",true);return s;}
    @BeforeEach void fixture(){
        var registration=new OperatingServices.Registration("app","source","main","arm","env","pipeline","Dockerfile","test","",0);
        var input=new OkeDeploymentSetup.Input("env","repo","image","app","description","apps","app","arm64",2,100,512,8080,"/readyz","","pull","","",true);
        when(services.get(any(),eq("app"))).thenReturn(new OperatingServices.Entry(registration,input,"connection","cluster","",List.of(),"revision"));
        when(automation.view(any(),eq("app"))).thenReturn(Optional.empty());
    }
    @Test void emptySettingsUseSharedFormWithoutExecuting()throws Exception{
        mvc.perform(get("/services/releases").param("selected","app").with(authentication(operator)).session(session()))
            .andExpect(status().isOk()).andExpect(content().string(containsString("ui-page-header")))
            .andExpect(content().string(containsString("필수 GitHub Actions 검사 이름"))).andExpect(content().string(containsString("같은 커밋")));
        verify(automation,never()).poll(any(),anyString());
    }
    @Test void reportMarkupIsEscapedAndLinksToOriginalEvidence()throws Exception{
        var now=Instant.parse("2026-11-30T00:00:00Z");
        var settings=new Settings(new Scope(connection,"ap-seoul-1","demo-tenancy"),"app","revision","https://github.com/owner/app",true,false,List.of("security"),"v1.0.0",now);
        var published=new Published(1,"v1.1.0",now,false,"https://github.com/owner/app/releases/tag/v1.1.0");
        var check=new Check(1,"security","a".repeat(40),"github-actions","completed","failure","<script>alert(1)</script>","https://github.com/owner/app/actions/runs/1");
        var attempt=new Attempt("a",published,"a".repeat(40),"WAITING_CHECKS","",List.of(check),"","검사 실패",now,now);
        when(automation.view(any(),eq("app"))).thenReturn(Optional.of(new Snapshot("id",settings,List.of(attempt),now,"")));
        mvc.perform(get("/services/releases").param("selected","app").with(authentication(operator)).session(session()))
            .andExpect(status().isOk()).andExpect(content().string(containsString("&lt;script&gt;")))
            .andExpect(content().string(not(containsString("<script>alert")))).andExpect(content().string(containsString("원본 보고서")));
    }
    @Test void writesRequireAuthenticationAndCsrfAndUseCurrentScope()throws Exception{
        mvc.perform(get("/services/releases").param("selected","app")).andExpect(status().is3xxRedirection());
        mvc.perform(post("/services/releases/poll").param("selected","app").with(authentication(operator)).session(session())).andExpect(status().isForbidden());
        mvc.perform(post("/services/releases/configure").with(csrf()).with(authentication(operator)).session(session()).param("selected","app").param("repository","https://github.com/owner/app").param("requiredChecks","test,security").param("enabled","true").param("confirmed","true").param("region","attacker"))
            .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/services/releases?selected=app"));
        verify(automation).configure(argThat(c->c.connection().equals(connection)&&!c.region().equals("attacker")),eq("app"),anyString(),eq(false),eq("test,security"),eq(true),eq(true));
    }
}
