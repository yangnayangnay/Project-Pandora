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
        meta.put("customer_tags",service.customerTags(actor()));
        meta.put("follow_channels",CrmFollowUps.CHANNELS);
        meta.put("follow_outcomes",CrmFollowUps.OUTCOMES);
        return ApiResponse.success(meta);
    }
    @GetMapping("/customers") public ApiResponse<?> customers(@RequestParam(defaultValue="") String q,@RequestParam(required=false) String kind,@RequestParam(required=false) Long owner) {return ApiResponse.success(service.filteredCustomers(actor(),q,kind,owner));}
    @PostMapping("/customer-tags")
    public ApiResponse<?> configureTag(@RequestBody Map<String,Object> data){
        service.configureTag(actor(),data);
        return ApiResponse.success();
    }
    @PutMapping("/customers/{customer}/banquet")
    public ApiResponse<?> banquet(@PathVariable long customer,@RequestBody Map<String,Object> data){
        service.banquet(actor(),customer,data);
        return ApiResponse.success();
    }
    @PostMapping("/customers/{customer}/followups")
    public ApiResponse<?> follow(@PathVariable long customer,@RequestBody Map<String,Object> data){
        return ApiResponse.success(service.follow(actor(),customer,null,data));
    }
    @PutMapping("/customers/{customer}/followups/{id}")
    public ApiResponse<?> editFollow(@PathVariable long customer,@PathVariable long id,@RequestBody Map<String,Object> data){
        return ApiResponse.success(service.follow(actor(),customer,id,data));
    }
    @PutMapping("/customers/{customer}/followups/{id}/complete")
    public ApiResponse<?> completeFollow(@PathVariable long customer,@PathVariable long id,@RequestBody Map<String,Object> data){
        service.completeFollow(actor(),customer,id,data);
        return ApiResponse.success();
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
    @GetMapping("/customers/{id}") public ApiResponse<?> customer(@PathVariable long id) {return ApiResponse.success(service.customer(actor(),id));}
    @GetMapping("/services/{id}") public ApiResponse<?> service(@PathVariable long id){return ApiResponse.success(service.serviceDetail(actor(),id));}
    @PostMapping("/customers") public ApiResponse<?> createCustomer(@RequestBody Map<String,Object> data) {return ApiResponse.success(service.saveCustomer(actor(),null,data));}
    @PutMapping("/customers/{id}") public ApiResponse<?> updateCustomer(@PathVariable long id,@RequestBody Map<String,Object> data) {return ApiResponse.success(service.saveCustomer(actor(),id,data));}
    @PutMapping("/customers/{id}/collaborators") public ApiResponse<?> customerCollaborators(@PathVariable long id,@RequestBody Map<String,Object> data) {return ApiResponse.success(service.saveCustomerCollaborators(actor(),id,data));}
    @PutMapping("/customers/{id}/tasks") public ApiResponse<?> customerTasks(@PathVariable long id,@RequestBody Map<String,Object> data) {return ApiResponse.success(service.saveCustomerTasks(actor(),id,data));}
    @PostMapping("/customers/{id}/{kind}") public ApiResponse<?> record(@PathVariable long id,@PathVariable String kind,@RequestBody Map<String,Object> data) {return ApiResponse.success(service.addCustomerRecord(actor(),id,kind,data));}
    @GetMapping("/businesses") public ApiResponse<?> businesses(@RequestParam(defaultValue="") String q,@RequestParam(required=false) Long employee,@RequestParam(required=false) String kind,@RequestParam(required=false) Long owner,@RequestParam(required=false) Long participant,@RequestParam(required=false) Long customer,@RequestParam(required=false) Long task) {return ApiResponse.success(service.filteredBusinesses(actor(),q,kind,employee,owner,participant,customer,task));}
    @GetMapping("/businesses/{id}") public ApiResponse<?> business(@PathVariable long id) {return ApiResponse.success(service.business(actor(),id));}
    @PostMapping("/businesses") public ApiResponse<?> createBusiness(@RequestBody Map<String,Object> data) {return ApiResponse.success(service.saveBusiness(actor(),null,data));}
    @PutMapping("/businesses/{id}") public ApiResponse<?> updateBusiness(@PathVariable long id,@RequestBody Map<String,Object> data) {return ApiResponse.success(service.saveBusiness(actor(),id,data));}
    @GetMapping("/employees/{id}") public ApiResponse<?> employee(@PathVariable long id) {return ApiResponse.success(service.employeeDetail(actor(),id));}
    @PutMapping("/employees/{id}") public ApiResponse<?> saveEmployee(@PathVariable long id,@RequestBody Map<String,Object> data) {service.saveEmployee(actor(),id,data);return ApiResponse.success();}
    @GetMapping("/contracts") public ApiResponse<?> contracts() {return ApiResponse.success(service.contracts(actor()));}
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
