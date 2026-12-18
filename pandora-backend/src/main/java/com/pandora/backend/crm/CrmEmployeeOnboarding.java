package com.pandora.backend.crm;

import com.pandora.backend.user.AccountCreationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Service
public class CrmEmployeeOnboarding {
    private final AccountCreationService accounts;
    private final CrmAccess access;
    private final CrmService crm;
    private final CrmAttachments attachments;

    public CrmEmployeeOnboarding(AccountCreationService accounts, CrmAccess access,
                                 CrmService crm, CrmAttachments attachments) {
        this.accounts = accounts;
        this.access = access;
        this.crm = crm;
        this.attachments = attachments;
    }

    @Transactional(rollbackFor = IOException.class)
    public Map<String, Object> create(long actor, Map<String, Object> account,
                                       Map<String, Object> contract, MultipartFile file) throws IOException {
        access.admin(actor);
        var created = accounts.create(account);
        long employeeId = ((Number) created.get("id")).longValue();
        var agreement = new LinkedHashMap<>(contract);
        agreement.remove("employee_id");
        agreement.put("party_b_name", CrmService.text(account, "realName", 120, true));
        agreement.put("party_b_id_number", CrmService.text(account, "idCard", 32, true).toUpperCase(Locale.ROOT));
        long contractId = crm.archiveOnboardingContract(actor, employeeId, agreement);
        attachments.upload(actor, contractId, file);
        var result = new LinkedHashMap<>(created);
        result.put("contractId", contractId);
        return result;
    }
}
