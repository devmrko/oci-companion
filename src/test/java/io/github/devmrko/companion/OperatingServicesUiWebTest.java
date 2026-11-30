package io.github.devmrko.companion;

import io.github.devmrko.companion.domain.Models.Connection;
import io.github.devmrko.companion.port.*;
import io.github.devmrko.companion.service.OperatingServices;
import java.util.List;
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
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties="companion.data-dir=${java.io.tmpdir}/companion-service-workspace")
@ActiveProfiles("demo") @AutoConfigureMockMvc
class OperatingServicesUiWebTest {
 @Autowired MockMvc mvc;
 @MockitoBean OperatingServices services;
 @MockitoBean DeploymentEnvironments environments;
 final Connection connection=new Connection("DEMO","demo-tenancy","demo-user","ap-seoul-1","test",false);
 final UsernamePasswordAuthenticationToken operator=UsernamePasswordAuthenticationToken.authenticated(connection,null,List.of(new SimpleGrantedAuthority("ROLE_OPERATOR")));
 final OperatingServices.Entry entry=new OperatingServices.Entry(new OperatingServices.Registration("orders","source","main","arm","environment","pipeline","Dockerfile","pytest","",0),new OkeDeploymentSetup.Input("environment","registry","image","orders","preview","apps","orders","arm64",1,100,512,8080,"/readyz","","pull","","",true),"app","cluster","",List.of(),"revision");
 MockHttpSession session(){var s=new MockHttpSession();s.setAttribute("scopeLoaded",true);return s;}
 @BeforeEach void fixtures(){when(services.list(any())).thenReturn(List.of(entry));when(services.get(any(),eq("orders"))).thenReturn(entry);when(services.recent(any(),eq("orders"))).thenReturn(List.of(new OperatingServices.Release("run",entry,"a".repeat(40),"build","deployment","DEPLOYED","")));}
 @Test void listIsReadOnlyAndDoesNotLoadDetailOrRegistrationProviders()throws Exception{
  mvc.perform(get("/services").with(authentication(operator)).session(session())).andExpect(status().isOk())
   .andExpect(content().string(containsString("id=\"service-list\""))).andExpect(content().string(containsString("배포 요청됨 (DEPLOYED)")))
   .andExpect(content().string(not(containsString("name=\"commit\"")))).andExpect(content().string(not(containsString("id=\"service-settings\""))));
  verifyNoInteractions(environments);verify(services,never()).commits(any(),any());verify(services,never()).status(any(),anyString());
 }
 @Test void historyAndSettingsKeepSelectionAndDoNotLoadCommits()throws Exception{
  mvc.perform(get("/services").param("selected","orders").param("tab","history").with(authentication(operator)).session(session())).andExpect(status().isOk())
   .andExpect(content().string(containsString("id=\"service-history\""))).andExpect(content().string(containsString("selected=orders&amp;tab=settings")))
   .andExpect(content().string(not(containsString("action=\"/services/remove\"")))).andExpect(content().string(not(containsString("id=\"service-list\""))));
  mvc.perform(get("/services").param("selected","orders").param("tab","settings").with(authentication(operator)).session(session())).andExpect(status().isOk())
   .andExpect(content().string(containsString("id=\"service-settings\""))).andExpect(content().string(containsString("action=\"/services/remove\"")))
   .andExpect(content().string(containsString("name=\"confirmed\""))).andExpect(content().string(not(containsString("name=\"commit\""))));
  verifyNoInteractions(environments);verify(services,never()).commits(any(),any());
 }
 @Test void overviewLoadsCommitsAndInvalidTabFallsBack()throws Exception{
  mvc.perform(get("/services").param("selected","orders").param("tab","invalid").with(authentication(operator)).session(session())).andExpect(status().isOk())
   .andExpect(model().attribute("serviceTab","overview")).andExpect(content().string(containsString("id=\"service-overview\"")));
  verify(services).commits(any(),eq(entry));
 }
 @Test void registrationIsSeparateAndRemovalStillRequiresCsrfAndConfirmation()throws Exception{
  when(environments.environments(any(),anyString(),anyString())).thenReturn(List.of());
  mvc.perform(get("/services").param("view","register").with(authentication(operator)).session(session())).andExpect(status().isOk())
   .andExpect(content().string(containsString("id=\"service-registration\""))).andExpect(content().string(not(containsString("id=\"service-list\""))));
  mvc.perform(post("/services/remove").param("selected","orders").param("confirmed","true").with(authentication(operator)).session(session())).andExpect(status().isForbidden());
  mvc.perform(post("/services/remove").param("selected","orders").with(csrf()).with(authentication(operator)).session(session())).andExpect(view().name("operating-service-error"));
  verify(services,never()).remove(any(),anyString());
 }
}
