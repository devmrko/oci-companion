package io.github.devmrko.companion.web;

import io.github.devmrko.companion.port.ObservabilitySetup;
import io.github.devmrko.companion.adapter.AgentConnectionRegistry;
import io.github.devmrko.companion.service.Errors;
import jakarta.servlet.http.*;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller @Profile("!legacy")
public class ObservabilityPages {
 private final CatalogPages catalog;private final ObservabilitySetup setup;private final AgentConnectionRegistry registry;
 public ObservabilityPages(CatalogPages catalog,ObservabilitySetup setup,AgentConnectionRegistry registry){this.catalog=catalog;this.setup=setup;this.registry=registry;}
 private CatalogPages.Selection scope(Authentication a,HttpSession session){var c=SecurityConfig.connection(a);if(c.demo()||session.getAttribute("scopeInvalid")!=null)throw new IllegalArgumentException("실제 프로파일과 리전·구획을 선택하세요.");return catalog.selection(c,session);}
 @GetMapping("/agents/connections/observability/installation.zip") @ResponseBody org.springframework.http.ResponseEntity<byte[]> bundle(Authentication a,HttpSession session,@RequestParam String provider)throws java.io.IOException{
  scope(a,session);
  var files=setup.installationFiles(provider);
  var bytes=new java.io.ByteArrayOutputStream();
  try(var zip=new java.util.zip.ZipOutputStream(bytes)){
   for(var file:files.entrySet()){zip.putNextEntry(new java.util.zip.ZipEntry(file.getKey()));zip.write(file.getValue().getBytes(java.nio.charset.StandardCharsets.UTF_8));zip.closeEntry();}
  }
  return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).header("Content-Disposition","attachment; filename="+provider+"-installation.zip").contentType(org.springframework.http.MediaType.APPLICATION_OCTET_STREAM).body(bytes.toByteArray());
 }
 @GetMapping("/agents/connections/observability/grafana-compose.yaml") @ResponseBody org.springframework.http.ResponseEntity<org.springframework.core.io.Resource> installation(Authentication a,HttpSession session){
  scope(a,session);
  return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).header("Content-Disposition","attachment; filename=compose.yaml").contentType(org.springframework.http.MediaType.TEXT_PLAIN).body(new org.springframework.core.io.ClassPathResource("observability/grafana-compose.yaml"));
 }
 @GetMapping("/agents/connections/observability/environment.txt") @ResponseBody org.springframework.http.ResponseEntity<String> environment(Authentication a,HttpSession session,@RequestParam String selected){
  var s=scope(a,session);var settings=setup.get(SecurityConfig.connection(a),s.region(),s.compartment(),selected);
  if(settings==null)throw new IllegalArgumentException("연결 설정을 먼저 저장하세요.");
  return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).header("Content-Disposition","attachment; filename=observability-environment.txt").contentType(org.springframework.http.MediaType.TEXT_PLAIN).body(setup.instrumentation(settings));
 }
 @GetMapping("/agents/connections/observability") String page(Authentication a,HttpServletRequest request,Model m,@RequestParam String selected,@RequestParam(defaultValue="") String provider,@RequestParam(defaultValue="") String step){
  catalog.navigation(a,request,m);var s=scope(a,request.getSession());var c=SecurityConfig.connection(a);var app=registry.get(c,s.region(),s.compartment(),selected);var saved=setup.get(c,s.region(),s.compartment(),selected);
  String product=provider.isBlank()?(saved==null?"grafana":saved.provider()):provider;var choice=setup.providers().stream().filter(p->p.id().equals(product)).findFirst().orElseThrow(()->Errors.INVALID.exception());
  m.addAttribute("selection",s);m.addAttribute("selected",app.id());m.addAttribute("app",app);m.addAttribute("providers",setup.providers());m.addAttribute("provider",choice);m.addAttribute("configuredProvider",saved==null?"":saved.provider());
  var current=saved!=null&&saved.provider().equals(product)?saved:null;
  String phase=step.isBlank()?(current!=null?"verify":provider.isBlank()?"choose":"configure"):step;
  if(!java.util.Set.of("choose","configure","verify").contains(phase))throw Errors.INVALID.exception();
  if(phase.equals("verify")&&current==null)phase="configure";
  m.addAttribute("step",phase);
  m.addAttribute("saved",current);
  if(!m.containsAttribute("form"))m.addAttribute("form",current);m.addAttribute("scopeBack","/agents/connections");
  if(current!=null){m.addAttribute("instrumentation",setup.instrumentation(current));m.addAttribute("signals",setup.signals(current));}
  return "observability-setup";
 }
 @PostMapping("/agents/connections/observability") String save(Authentication a,HttpSession session,RedirectAttributes flash,@RequestParam String selected,@RequestParam String region,@RequestParam String compartment,@RequestParam String provider,@RequestParam String dashboard,@RequestParam String endpoint,@RequestParam String service,@RequestParam String runtime,@RequestParam(defaultValue="") String agentId){
  CatalogPages.Selection s;
  try{s=scope(a,session);}catch(IllegalArgumentException|IllegalStateException e){flash.addFlashAttribute("message","현재 연결·리전·구획을 다시 선택하세요. 설정을 저장하지 않았습니다.");return "redirect:/agents/connections";}
  if(!s.region().equals(region)||!s.compartment().equals(compartment)){flash.addFlashAttribute("message","리전·구획이 바뀌어 저장하지 않았습니다. 현재 범위에서 앱을 다시 선택하세요.");return "redirect:/agents/connections";}
  if(setup.providers().stream().noneMatch(p->p.id().equals(provider))){flash.addFlashAttribute("message","분석 도구를 다시 선택하세요. 설정을 저장하지 않았습니다.");return "redirect:/agents/connections";}
  var input=new ObservabilitySetup.Settings(provider,dashboard.strip(),endpoint.strip(),service.strip(),runtime,agentId.strip());
  String next="verify";
  try{setup.save(SecurityConfig.connection(a),region,compartment,selected,input);flash.addFlashAttribute("message","연결 설정 저장 · 실제 수집은 분석 도구에서 확인하세요.");}catch(IllegalArgumentException e){flash.addFlashAttribute("message",e.getMessage());flash.addFlashAttribute("form",input);next="configure";}
  return "redirect:/agents/connections/observability?selected="+java.net.URLEncoder.encode(selected,java.nio.charset.StandardCharsets.UTF_8)+"&provider="+java.net.URLEncoder.encode(provider,java.nio.charset.StandardCharsets.UTF_8)+"&step="+next;
 }
}
