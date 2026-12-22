package com.pandora.backend.crm;

import com.pandora.backend.common.ApiResponse;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/crm")
public class CrmController {
    private final CrmService service;private final CrmAttachments files;private final CrmAccess access;
    @org.springframework.beans.factory.annotation.Autowired private CrmMallWorkbookImport mallImport;
    public CrmController(CrmService service,CrmAttachments files,CrmAccess access) {this.service=service;this.files=files;this.access=access;}
    private long actor() {return (Long)SecurityContextHolder.getContext().getAuthentication().getPrincipal();}
    @GetMapping("/membership-options") public ApiResponse<?> membershipOptions(){return ApiResponse.success(service.membershipOptions(actor()));}
    @PostMapping("/membership-options/{kind}") public ApiResponse<?> createMembershipOption(@PathVariable String kind,@RequestBody Map<String,Object> data){return ApiResponse.success(service.saveMembershipOption(actor(),kind,null,data));}
    @PutMapping("/membership-options/{kind}/{id}") public ApiResponse<?> updateMembershipOption(@PathVariable String kind,@PathVariable long id,@RequestBody Map<String,Object> data){return ApiResponse.success(service.saveMembershipOption(actor(),kind,id,data));}
    @PutMapping("/customers/{id}/membership-selections") public ApiResponse<?> membershipSelections(@PathVariable long id,@RequestBody Map<String,Object> data){return ApiResponse.success(service.saveMembershipSelections(actor(),id,data));}
    @GetMapping("/business-types") public ApiResponse<?> businessTypes(){return ApiResponse.success(service.businessTypes(actor()));}
    @PostMapping("/business-types") public ApiResponse<?> createType(@RequestBody Map<String,Object> data){service.saveBusinessType(actor(),null,data);return ApiResponse.success();}
    @PutMapping("/business-types/{id}") public ApiResponse<?> updateType(@PathVariable long id,@RequestBody Map<String,Object> data){service.saveBusinessType(actor(),id,data);return ApiResponse.success();}
    @GetMapping("/tasks/{id}/businesses") public ApiResponse<?> taskBusinesses(@PathVariable long id){return ApiResponse.success(service.taskBusinesses(actor(),id));}
    @GetMapping("/tasks/{id}/customers") public ApiResponse<?> taskCustomers(@PathVariable long id){return ApiResponse.success(service.taskCustomers(actor(),id));}
    @GetMapping("/tasks") public ApiResponse<?> tasks() {return ApiResponse.success(service.visibleTasks(actor()));}
    @GetMapping("/employees") public ApiResponse<?> employees(@RequestParam(defaultValue="") String q,@RequestParam(required=false) String role,@RequestParam(required=false) Long department,@RequestParam(required=false) Long team) {return ApiResponse.success(service.employees(actor(),q,role,department,team));}
    @GetMapping("/meta") public ApiResponse<?> meta() {
        String role=access.role(actor());
        var meta=new LinkedHashMap<String,Object>();
        var types=service.businessTypes(actor());
        meta.put("actor_id",actor());
        meta.put("people",access.people(actor()));
        meta.put("business_types",types.stream().filter(t->((Number)t.get("enabled")).intValue()==1).map(t->t.get("name")).toList());
        meta.put("business_type_catalog",types);
        meta.put("can_create",!"ADMIN".equals(role));
        meta.put("can_grant","ADMIN".equals(role));
        meta.put("orders_connected",false);
        meta.put("automatic_reminders",false);
        meta.put("contract_reminders",true);
        meta.put("contract_reminder_policy","CALENDAR_MONTH");
        meta.put("follow_channels",CrmFollowUps.CHANNELS);
        meta.put("follow_outcomes",CrmFollowUps.OUTCOMES);
        return ApiResponse.success(meta);
    }
    @GetMapping("/customers") public ApiResponse<?> customers(@RequestParam(defaultValue="") String q,@RequestParam(required=false) String kind,@RequestParam(required=false) Long owner) {return ApiResponse.success(service.filteredCustomers(actor(),q,kind,owner));}
    @PutMapping("/customers/{customer}/banquet")
    public ApiResponse<?> banquet(@PathVariable long customer,@RequestBody Map<String,Object> data){
        service.banquet(actor(),customer,data);
        return ApiResponse.success();
    }
    @PostMapping(value="/customers/{customer}/followups/with-files",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<?> followWithFiles(@PathVariable long customer,@RequestParam(required=false) Long editId,
            @RequestParam(required=false) Long planId,@RequestPart("record") Map<String,Object> record,
            @RequestPart("file") List<MultipartFile> attachments) throws java.io.IOException {
        return ApiResponse.success(service.followWithFiles(actor(),customer,editId,planId,record,attachments));
    }
    @PostMapping("/customers/{customer}/followups")
    public ApiResponse<?> follow(@PathVariable long customer,@RequestBody Map<String,Object> data){
        return ApiResponse.success(service.follow(actor(),customer,null,data));
    }
    @PutMapping("/customers/{customer}/followups/{id}")
    public ApiResponse<?> editFollow(@PathVariable long customer,@PathVariable long id,@RequestBody Map<String,Object> data){
        return ApiResponse.success(service.follow(actor(),customer,id,data));
    }
    @DeleteMapping("/customers/{customer}/followups/{id}")
    public ApiResponse<?> deleteFollow(@PathVariable long customer,@PathVariable long id,@RequestParam long revision){
        service.deleteFollow(actor(),customer,id,revision);
        return ApiResponse.success();
    }
    @PutMapping("/customers/{customer}/followups/{id}/complete")
    public ApiResponse<?> completeFollow(@PathVariable long customer,@PathVariable long id,@RequestBody Map<String,Object> data){
        return ApiResponse.success(service.completeFollow(actor(),customer,id,data));
    }
    @GetMapping("/customers/{customer}/followups/{id}/history")
    public ApiResponse<?> followHistory(@PathVariable long customer,@PathVariable long id){
        return ApiResponse.success(service.followHistory(actor(),customer,id));
    }
    @PutMapping("/mall-members")
    public ApiResponse<?> registerMallMember(@jakarta.validation.Valid @RequestBody CrmMallMembers.Member member) {
        return ApiResponse.success(service.registerMallMember(actor(),member));
    }
    @GetMapping("/customers/{id}/mall-candidates")
    public ApiResponse<?> mallCandidates(@PathVariable long id,@RequestParam String q) {
        return ApiResponse.success(service.mallCandidates(actor(),id,q));
    }
    @PutMapping("/customers/{id}/mall-member")
    public ApiResponse<?> linkMallMember(@PathVariable long id,@RequestBody Map<String,Object> data) {
        service.linkMallMember(actor(),id,data);
        return ApiResponse.success();
    }
    @GetMapping("/orders/export")
    public ResponseEntity<byte[]> exportOrders(@RequestParam(defaultValue="") String q,
            @RequestParam(required=false) String kind,@RequestParam(required=false) Long owner) throws java.io.IOException {
        var orders=service.exportableOrders(actor(),q,kind,owner);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(CrmOrderWorkbook.CONTENT_TYPE))
                .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment()
                        .filename(CrmOrderWorkbook.FILENAME,StandardCharsets.UTF_8).build().toString())
                .header("X-Export-Row-Count",Integer.toString(orders.rows().size()))
                .header("X-Export-Customer-Count",Integer.toString(orders.customerCount()))
                .header("X-Export-Person-Count",Integer.toString(orders.personCount()))
                .header("X-Export-Linked-Count",Integer.toString(orders.linkedCount()))
                .header("X-Export-Mall-Only-Count",Integer.toString(orders.mallOnlyCount()))
                .header("X-Export-Customer-Only-Count",Integer.toString(orders.customerOnlyCount()))
                .header("X-Export-Order-Count",Integer.toString(orders.orderCount()))
                .body(CrmOrderWorkbook.write(orders.rows()));
    }
    @PostMapping(value="/mall-imports",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<?> importMall(@RequestParam("file") MultipartFile file) throws java.io.IOException {
        return ApiResponse.success(mallImport.upload(actor(),file));
    }
    @GetMapping("/mall-imports") public ApiResponse<?> mallImports(){return ApiResponse.success(mallImport.history(actor()));}
    @GetMapping("/mall-imports/{id}/rows") public ApiResponse<?> mallImportRows(@PathVariable String id){return ApiResponse.success(mallImport.rows(actor(),id));}
    @GetMapping("/customers/{id}") public ApiResponse<?> customer(@PathVariable long id) {return ApiResponse.success(service.customer(actor(),id));}
    @GetMapping("/services/{id}") public ApiResponse<?> service(@PathVariable long id){return ApiResponse.success(service.serviceDetail(actor(),id));}
    @PostMapping("/customers") public ApiResponse<?> createCustomer(@RequestBody Map<String,Object> data) {return ApiResponse.success(service.saveCustomer(actor(),null,data));}
    @DeleteMapping("/customers/{id}")
    public ApiResponse<?> deleteCustomer(@PathVariable long id,@RequestParam long revision){
        service.archiveCustomer(actor(),id,revision);
        return ApiResponse.success();
    }
    @PutMapping("/customers/{id}") public ApiResponse<?> updateCustomer(@PathVariable long id,@RequestBody Map<String,Object> data) {return ApiResponse.success(service.saveCustomer(actor(),id,data));}
    @PutMapping("/customers/{id}/collaborators") public ApiResponse<?> customerCollaborators(@PathVariable long id,@RequestBody Map<String,Object> data) {return ApiResponse.success(service.saveCustomerCollaborators(actor(),id,data));}
    @PutMapping("/customers/{id}/tasks") public ApiResponse<?> customerTasks(@PathVariable long id,@RequestBody Map<String,Object> data) {return ApiResponse.success(service.saveCustomerTasks(actor(),id,data));}
    @PutMapping("/customers/{id}/contacts/{contactId}")
    public ApiResponse<?> updateContact(@PathVariable long id,@PathVariable long contactId,@RequestBody Map<String,Object> data) {
        return ApiResponse.success(service.updateContact(actor(),id,contactId,data));
    }
    @PostMapping("/customers/{id}/{kind}") public ApiResponse<?> record(@PathVariable long id,@PathVariable String kind,@RequestBody Map<String,Object> data) {return ApiResponse.success(service.addCustomerRecord(actor(),id,kind,data));}
    @GetMapping("/businesses") public ApiResponse<?> businesses(@RequestParam(defaultValue="") String q,@RequestParam(required=false) Long employee,@RequestParam(required=false) String kind,@RequestParam(required=false) Long owner,@RequestParam(required=false) Long participant,@RequestParam(required=false) Long customer,@RequestParam(required=false) Long task) {return ApiResponse.success(service.filteredBusinesses(actor(),q,kind,employee,owner,participant,customer,task));}
    @GetMapping("/businesses/{id}") public ApiResponse<?> business(@PathVariable long id) {return ApiResponse.success(service.business(actor(),id));}
    @PostMapping("/businesses") public ApiResponse<?> createBusiness(@RequestBody Map<String,Object> data) {return ApiResponse.success(service.saveBusiness(actor(),null,data));}
    @PutMapping("/businesses/{id}") public ApiResponse<?> updateBusiness(@PathVariable long id,@RequestBody Map<String,Object> data) {return ApiResponse.success(service.saveBusiness(actor(),id,data));}
    @GetMapping("/employees/{id}") public ApiResponse<?> employee(@PathVariable long id) {return ApiResponse.success(service.employeeDetail(actor(),id));}
    @PutMapping("/employees/{id}") public ApiResponse<?> saveEmployee(@PathVariable long id,@RequestBody Map<String,Object> data) {service.saveEmployee(actor(),id,data);return ApiResponse.success();}
    @GetMapping("/contracts") public ResponseEntity<ApiResponse<?>> contracts() {return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(service.contracts(actor())));}
    @GetMapping("/contracts/{id}") public ResponseEntity<ApiResponse<?>> contract(@PathVariable long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(service.contractDetail(actor(),id)));
    }
    @PostMapping("/contracts") public ApiResponse<?> createContract(@RequestBody Map<String,Object> data) {return ApiResponse.success(service.contract(actor(),null,data));}
    @PutMapping("/contracts/{id}") public ApiResponse<?> updateContract(@PathVariable long id,@RequestBody Map<String,Object> data) {return ApiResponse.success(service.contract(actor(),id,data));}
    @PostMapping("/contracts/{id}/attachments") public ApiResponse<?> upload(@PathVariable long id,@RequestParam MultipartFile file) throws java.io.IOException {return ApiResponse.success(files.upload(actor(),id,file));}
    @GetMapping("/attachments/{id}") public ResponseEntity<org.springframework.core.io.Resource> download(@PathVariable long id) {
        return downloadResponse(files.info(actor(),id));
    }
    @PostMapping("/followups/{id}/attachments")
    public ApiResponse<?> uploadFollow(@PathVariable long id,@RequestParam MultipartFile file) throws java.io.IOException {
        return ApiResponse.success(files.uploadFollow(actor(),id,file));
    }
    @GetMapping("/followup-attachments/{id}")
    public ResponseEntity<org.springframework.core.io.Resource> downloadFollow(@PathVariable long id) {
        return downloadResponse(files.followInfo(actor(),id));
    }
    private ResponseEntity<org.springframework.core.io.Resource> downloadResponse(Map<String,Object> info) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options","nosniff").header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(info.get("name").toString(),StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(info.get("media_type").toString())).body(files.resource(info));
    }
    @GetMapping("/grants") public ApiResponse<?> grants(@RequestParam(defaultValue="") String q,@RequestParam(required=false) String resource_type,@RequestParam(required=false) String permission,@RequestParam(required=false) Long user_id) {return ApiResponse.success(service.grants(actor(),q,resource_type,permission,user_id));}
    @GetMapping("/grant-targets") public ApiResponse<?> grantTargets(@RequestParam String resource_type,@RequestParam(defaultValue="") String q) {return ApiResponse.success(service.grantTargets(actor(),resource_type,q));}
    @PostMapping("/grants") public ApiResponse<?> grant(@RequestBody Map<String,Object> data) {service.grant(actor(),data);return ApiResponse.success();}
    @DeleteMapping("/grants/{id}") public ApiResponse<?> revoke(@PathVariable long id) {service.revoke(actor(),id);return ApiResponse.success();}
}
