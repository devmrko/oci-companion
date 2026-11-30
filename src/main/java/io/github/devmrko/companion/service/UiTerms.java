package io.github.devmrko.companion.service;
import java.util.*;
import org.springframework.stereotype.Component;
/** UI vocabulary only. OCI resource identity and API fields remain unchanged. */
@Component("uiTerms")
public class UiTerms {
 public record Term(String key,String label,String nativeName,String description,String console,String cli) {
  public String displayName(){return nativeName.equals(label)?label:nativeName+"("+label+")";}
 }
 public record Status(String label,String tone) {}
 public Status status(String state){
  return switch(Objects.toString(state,"UNKNOWN")){
   case "FIRING" -> new Status("발생 · FIRING","danger");
   case "OK" -> new Status("조건 미충족 · OK","success");
   case "DISABLED" -> new Status("규칙 비활성","neutral");
   case "UNKNOWN" -> new Status("미확인 (UNKNOWN)","neutral");
   case "SUCCEEDED" -> new Status("성공 (SUCCEEDED)","success");
   case "UP" -> new Status("정상 응답 (UP)","success");
   case "FAILED" -> new Status("실패 (FAILED)","danger");
   case "정상 응답 아님" -> new Status(state,"danger");
   case "ACCEPTED" -> new Status("접수됨 (ACCEPTED)","info");
   case "IN_PROGRESS" -> new Status("진행 중 (IN_PROGRESS)","info");
   case "CANCELING" -> new Status("취소 중 (CANCELING)","warning");
   case "CANCELED" -> new Status("취소됨 (CANCELED)","neutral");
   case "CHECKING" -> new Status("릴리스 확인 중 (CHECKING)","info");
   case "WAITING_CHECKS" -> new Status("검사 대기 (WAITING_CHECKS)","warning");
   case "WAITING_SOURCE" -> new Status("소스 동기화 대기 (WAITING_SOURCE)","warning");
   case "BUILD_SUBMITTING" -> new Status("빌드 요청 확인 중 (BUILD_SUBMITTING)","warning");
   case "BUILDING" -> new Status("빌드 진행 중 (BUILDING)","info");
   case "DEPLOY_SUBMITTING" -> new Status("배포 요청 확인 중 (DEPLOY_SUBMITTING)","warning");
   case "DEPLOYING" -> new Status("배포 확인 중 (DEPLOYING)","info");
   case "DEPLOYED" -> new Status("배포 요청됨 (DEPLOYED)","info");
   case "VERIFIED" -> new Status("버전·Ready 확인 (VERIFIED)","success");
   case "COMPLETED" -> new Status("완료 (COMPLETED)","neutral");
   case "SUCCESS" -> new Status("성공 (SUCCESS)","success");
   case "FAILURE" -> new Status("실패 (FAILURE)","danger");
   case "MISSING" -> new Status("미실행·결과 없음 (MISSING)","warning");
   case "SKIPPED" -> new Status("건너뜀 (SKIPPED)","warning");
   case "활성" -> new Status("활성","success");
   case "BLOCKED" -> new Status("설정 확인 필요 (BLOCKED)","danger");
   default -> new Status(Objects.toString(state,"미확인"),"neutral");
  };
 }
 private final List<Term> terms=List.of(
  new Term("compartment","리소스 구획","OCI Compartment","리소스·권한 관리 범위","Identity & Security → Compartments","oci iam compartment list --compartment-id <상위 구획 OCID> --all"),
  new Term("source","소스 저장소","Git Repository / OCI Code Repository","빌드할 코드와 브랜치","Developer Services → DevOps → 프로젝트 → Code Repositories","oci devops repository list --project-id <프로젝트 OCID> --all"),
  new Term("project","프로젝트","OCI DevOps Project","소스·파이프라인·로그의 관리 단위","Developer Services → DevOps → Projects","oci devops project list --compartment-id <구획 OCID> --all"),
  new Term("pipeline","빌드 파이프라인","OCI Build Pipeline","빌드·저장·배포 호출 순서와 설정","DevOps → 프로젝트 → Build Pipelines","oci devops build-pipeline list --compartment-id <구획 OCID> --all"),
  new Term("stage","빌드 단계","OCI Build Pipeline Stage","명령 실행·산출물 저장 작업","DevOps → 프로젝트 → Build Pipelines → 파이프라인","oci devops build-pipeline-stage list --build-pipeline-id <파이프라인 OCID> --all"),
  new Term("spec","빌드 명세","Build Specification · build_spec.yaml","빌드 명령·환경변수·출력 파일 설정","DevOps → Build Pipeline → Managed Build → Build spec file","oci devops build-pipeline-stage get --build-pipeline-stage-id <단계 OCID>"),
  new Term("registry","산출물 저장소","Artifact Registry / Container Registry","빌드한 파일·컨테이너 이미지 보관","Developer Services → Artifact Registry / Container Registry","oci artifacts repository list --compartment-id <구획 OCID> --all"),
  new Term("target","배포 대상","Deployment Target","VM·OKE·Container Instances·Functions 등 배포한 프로그램을 실행할 환경","Compute / Kubernetes Clusters / Container Instances / Functions","oci compute instance list --compartment-id <구획 OCID> --all"),
  new Term("deploy-pipeline","배포 파이프라인","Deployment Pipeline","배포 순서·대상·명세 설정","DevOps → 프로젝트 → Deployment Pipelines","oci devops deploy-pipeline list --compartment-id <구획 OCID> --all"),
  new Term("deployment","배포 실행","Deployment","선택한 파이프라인의 배포 실행과 결과","DevOps → 프로젝트 → Deployment Pipelines → Deployments","oci devops deployment list --compartment-id <구획 OCID> --all"),
  new Term("deployment-history","실행 이력","Deployment History","배포 실행별 상태·로그·결과","DevOps → Deployment Pipeline → Deployments","oci devops deployment list --compartment-id <구획 OCID> --all"),
  new Term("alarm","운영 경보","Alarm","현재 구획의 OCI Monitoring 경보 평가 상태","Observability & Management → Monitoring → Alarm Definitions","oci monitoring alarm-status list-alarms-status --compartment-id <구획 OCID>"),
  new Term("apm","관측 도구 연결","APM","분석 도구 연결·계측 설정. 실제 수집은 별도 확인","외부 APM 또는 OCI Application Performance Monitoring","oci apm-control-plane apm-domain list --compartment-id <구획 OCID>"),
  new Term("rollback","이전 배포 복구","Rollback","이전 성공 실행의 설정으로 다시 배포. 데이터 복구와는 다름","DevOps → Deployment → Manual Rollback","oci devops deployment create-single-stage-redeployment --help"),
  new Term("topic","알림 채널","OCI Notifications Topic","DevOps 이벤트 알림의 수신 주제","Developer Services → Notifications → Topics","oci ons topic list --compartment-id <구획 OCID> --all")
 );
 public Term get(String key){return terms.stream().filter(t->t.key().equals(key)).findFirst().orElseThrow();}
 public List<Term> all(){return terms;}
}
