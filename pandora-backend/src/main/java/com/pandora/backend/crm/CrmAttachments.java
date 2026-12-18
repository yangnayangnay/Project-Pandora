package com.pandora.backend.crm;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.core.io.*;
import com.pandora.backend.common.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.sql.Statement;

@Service
public class CrmAttachments {
    private final JdbcTemplate db;private final CrmAccess access;private final Path root;
    public CrmAttachments(JdbcTemplate db,CrmAccess access,@Value("${pandora.crm.private-dir:./pandora-private/crm}") String dir) {
        this.db=db;this.access=access;this.root=Path.of(dir).toAbsolutePath().normalize();
    }
    @Transactional public Map<String,Object> upload(long actor,long contract,MultipartFile file) throws java.io.IOException {
        access.require(access.contract(actor,contract,true));
        return store(actor,contract,file,false);
    }
    @Transactional public Map<String,Object> uploadFollow(long actor,long follow,MultipartFile file) throws java.io.IOException {
        new CrmFollowUps(db,access).requireAuthor(actor,follow);
        return store(actor,follow,file,true);
    }
    public Map<String,Object> followInfo(long actor,long id) {
        var records=db.queryForList("""
                SELECT a.*,f.customer_id FROM crm_followup_files a JOIN crm_followups f ON a.followup_id=f.id
                JOIN crm_customers c ON c.id=f.customer_id WHERE a.id=? AND c.archived=0
                """,id);
        if(records.isEmpty())throw new BusinessException(ErrorCode.NOT_FOUND);
        var info=records.get(0);
        access.require(access.customer(actor,CrmService.number(info.get("customer_id")),false));
        return info;
    }
    private Map<String,Object> store(long actor,long targetId,MultipartFile file,boolean follow) throws java.io.IOException {
        if(file.isEmpty()||file.getSize()>5*1024*1024) throw CrmService.invalid("附件须为不超过5MB的PDF、PNG或JPEG文件");
        byte[] bytes=file.getBytes();String media;
        if(bytes.length>=5 && new String(bytes,0,5,StandardCharsets.US_ASCII).equals("%PDF-")) media="application/pdf";
        else if(bytes.length>=8 && Arrays.equals(Arrays.copyOf(bytes,8),new byte[]{(byte)137,80,78,71,13,10,26,10})) media="image/png";
        else if(bytes.length>=3 && bytes[0]==(byte)255&&bytes[1]==(byte)216&&bytes[2]==(byte)255) media="image/jpeg";
        else throw CrmService.invalid("附件格式错误，仅支持PDF、PNG或JPEG");
        String name=Objects.toString(file.getOriginalFilename(),"附件").replaceAll("[\\\\/\\r\\n\\x00-\\x1f]","_");
        if(name.length()>180) throw CrmService.invalid("附件名称过长");
        Files.createDirectories(root);String key=UUID.randomUUID().toString();Path target=root.resolve(key);
        Files.createFile(target);
        try {
            Files.write(target, bytes, StandardOpenOption.WRITE);
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override public void afterCompletion(int status) {
                        if (status != STATUS_COMMITTED) {
                            try { Files.deleteIfExists(target); } catch (java.io.IOException ignored) {}
                        }
                    }
                });
            }
            var holder=new GeneratedKeyHolder();String finalMedia=media;
            String table=follow?"crm_followup_files(followup_id":"crm_attachments(contract_id";
            db.update(c->{var s=c.prepareStatement("INSERT INTO "+table+",storage_key,name,media_type,byte_size) VALUES(?,?,?,?,?)",new String[]{"id"});s.setLong(1,targetId);s.setString(2,key);s.setString(3,name);s.setString(4,finalMedia);s.setLong(5,bytes.length);return s;},holder);
            String label=follow?"跟进附件":"合同附件";
            new com.pandora.backend.audit.AuditService(db).record(actor,"crmUpload",follow?"FOLLOWUP":"CONTRACT",targetId,label+"更新","CRM_CHANGE","上传"+label+" #"+targetId);
            return Map.of("id",holder.getKey().longValue(),"name",name);
        } catch (java.io.IOException | RuntimeException error) {
            try { Files.deleteIfExists(target); } catch (java.io.IOException cleanupError) {
                error.addSuppressed(cleanupError);
            }
            throw error;
        }
    }
    public Map<String,Object> info(long actor,long id) {
        var rows=db.queryForList("SELECT * FROM crm_attachments WHERE id=?",id);
        if(rows.isEmpty()) throw new BusinessException(ErrorCode.NOT_FOUND);
        access.require(access.contract(actor,((Number)rows.get(0).get("contract_id")).longValue(),false));return rows.get(0);
    }
    public Resource resource(Map<String,Object> info) {
        Path path=root.resolve(info.get("storage_key").toString()).normalize();
        if(!path.startsWith(root)||!Files.isRegularFile(path)||Files.isSymbolicLink(path)) throw new BusinessException(ErrorCode.NOT_FOUND);
        return new FileSystemResource(path);
    }
}
