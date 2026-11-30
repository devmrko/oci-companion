package io.github.devmrko.companion;

import io.github.devmrko.companion.adapter.*;
import io.github.devmrko.companion.domain.Models.Connection;
import io.github.devmrko.companion.port.*;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

@SpringBootTest(properties="companion.data-dir=${java.io.tmpdir}/companion-common-operations-ui")
@ActiveProfiles("demo") @AutoConfigureMockMvc
class CommonOperationsUiWebTest {
 @Autowired MockMvc mvc;
 @MockitoBean DeploymentOperations operations;
 @MockitoBean AgentConnectionRegistry registry;
 @MockitoBean AgentHealth health;
 @MockitoBean OkeWorkloadHealth workload;
 final Connection connection=new Connection("DEMO","demo-tenancy","demo-user","ap-seoul-1","test",false);
 final UsernamePasswordAuthenticationToken operator=UsernamePasswordAuthenticationToken.authenticated(connection,null,List.of(new SimpleGrantedAuthority("ROLE_OPERATOR")));
 MockHttpSession session(){var s=new MockHttpSession();s.setAttribute("scopeLoaded",true);return s;}
 @BeforeEach void fixtures(){
  var app=new AgentConnectionRegistry.Registration("app","주문 <API>","검증","spring-actuator-v1","http://127.0.0.1:1","ref","DEMO","demo-tenancy","demo-user","ap-seoul-1","demo-tenancy");
  when(registry.list(any(),anyString(),anyString())).thenReturn(List.of(app));
  when(registry.get(any(),anyString(),anyString(),eq("app"))).thenReturn(app);
  when(registry.credentials(any(),anyString(),anyString())).thenReturn(List.of());
  when(health.check(any(),anyString(),anyString(),eq("app"))).thenReturn(new AgentHealth.Status("조회 실패","—",Instant.now().toString()));
  when(workload.check(any(),anyString(),anyString(),eq("app"),anyInt())).thenReturn(new OkeWorkloadHealth.Status("미설정","","",0,0,0,"now","",List.of()));
  when(operations.pipelines(any())).thenReturn(List.of(new DeploymentRuns.Pipeline("pipeline","주문 API","ACTIVE")));
  when(operations.history(any(),anyString(),anyString())).thenReturn(new DeploymentRuns.History(List.of(),""));
 }
 @Test void appListDoesNotFetchHealthAndDetailKeepsListSeparate()throws Exception{
  mvc.perform(get("/agents/connections").with(authentication(operator)).session(session()))
   .andExpect(status().isOk()).andExpect(content().string(containsString("ui-item-row")))
   .andExpect(content().string(containsString("주문 &lt;API&gt;")))
   .andExpect(content().string(not(containsString("name=\"address\""))));
  verifyNoInteractions(health,workload);
  mvc.perform(get("/agents/connections").param("selected","app").with(authentication(operator)).session(session()))
   .andExpect(status().isOk()).andExpect(content().string(containsString("data-tone=\"neutral\">조회 실패")))
   .andExpect(content().string(containsString("리소스 참조 추가")))
   .andExpect(content().string(not(containsString("ui-item-row"))))
   .andExpect(content().string(not(containsString("id=\"app-registration\""))));
 }
 @Test void loginCanLoadSharedStylesWhileOperationsRemainAuthenticated()throws Exception{
  mvc.perform(get("/ui-components.css")).andExpect(status().isOk())
   .andExpect(content().contentTypeCompatibleWith("text/css"))
   .andExpect(content().string(containsString(".ui-page-header")));
  mvc.perform(get("/ui-theme.css")).andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith("text/css"));
  mvc.perform(get("/icons.svg")).andExpect(status().isOk()).andExpect(content().string(containsString("id=\"monitor\"")));
  mvc.perform(get("/value-display.js")).andExpect(status().isOk()).andExpect(content().string(containsString("renderPre")));
  mvc.perform(get("/value-format.js")).andExpect(status().isOk()).andExpect(content().string(containsString("prettyJson")));
  mvc.perform(get("/deployments/runs")).andExpect(status().is3xxRedirection());
  mvc.perform(get("/agents/connections")).andExpect(status().is3xxRedirection());
 }
 @Test void registrationHasItsOwnViewAndUsesCurrentScope()throws Exception{
  mvc.perform(get("/agents/connections").param("view","register").with(authentication(operator)).session(session()))
   .andExpect(status().isOk()).andExpect(content().string(containsString("사용 가능한 인증 참조가 없습니다")))
   .andExpect(content().string(not(containsString("ui-item-row"))));
  verifyNoInteractions(health,workload);
 }
 @Test void deploymentDetailPrioritizesResultAndSeparatesRollbackFromPrimaryAction()throws Exception{
  when(operations.status(any(),eq("pipeline"),eq("run"))).thenReturn(new DeploymentRuns.Run("run","검증 실행","SUCCEEDED","이미지 검증 완료"));
  mvc.perform(get("/deployments/runs").param("pipeline","pipeline").param("run","run").with(authentication(operator)).session(session()))
   .andExpect(status().isOk()).andExpect(content().string(containsString("ui-page-header")))
   .andExpect(content().string(containsString("data-tone=\"success\">성공 (SUCCEEDED)")))
   .andExpect(content().string(containsString("Rollback(이전 배포 복구) 검토")))
   .andExpect(content().string(not(containsString("name=\"pipeline\""))))
   .andExpect(content().string(not(containsString("새 배포 구성·지원 대상"))));
  verify(operations,never()).prepare(any(),any());verify(operations,never()).execute(any(),anyString());
 }
 @Test void emptyPipelineAndUnknownRunDoNotLookSuccessful()throws Exception{
  when(operations.pipelines(any())).thenReturn(List.of());
  mvc.perform(get("/deployments/runs").with(authentication(operator)).session(session()))
   .andExpect(status().isOk()).andExpect(content().string(containsString("배포 파이프라인이 없습니다")));
  when(operations.status(any(),eq("pipeline"),eq("run"))).thenReturn(new DeploymentRuns.Run("run","검증 실행","UNKNOWN","조회 미확인"));
  mvc.perform(get("/deployments/runs").param("pipeline","pipeline").param("run","run").with(authentication(operator)).session(session()))
   .andExpect(status().isOk()).andExpect(content().string(containsString("data-tone=\"neutral\">미확인 (UNKNOWN)")))
   .andExpect(content().string(not(containsString("Rollback(이전 배포 복구) 검토"))));
 }
}
