package com.example.project_pandora.ui.crm;
import com.example.project_pandora.R;
import java.util.*;
public final class CrmForms {
    private CrmForms(){}
    public static final class Field {public final String key,type;public final int label;public final boolean required;Field(String key,int label,String type,boolean required){this.key=key;this.label=label;this.type=type;this.required=required;}}
    private static Field f(String key,int label,String type,boolean required){return new Field(key,label,type,required);}
    static final List<Field> PARTY_A = List.of(
            f("party_a_name", R.string.crm_contract_party_a_name, "text", false),
            f("party_a_representative", R.string.crm_contract_party_a_representative, "text", false));
    static final List<Field> PARTY_B = List.of(
            f("party_b_name", R.string.crm_contract_party_b_name, "text", false),
            f("party_b_gender", R.string.crm_contract_party_b_gender, "text", false),
            f("party_b_id_number", R.string.crm_contract_party_b_id, "text", false),
            f("party_b_contact", R.string.crm_contract_party_b_contact, "text", false),
            f("party_b_address", R.string.crm_contract_party_b_address, "multiline", false));

    private static List<Field> contractFields() {
        var fields = new ArrayList<>(List.of(
                f("employee_id", R.string.crm_employee, "person", true),
                f("name", R.string.crm_name, "text", true)));
        fields.addAll(PARTY_A);
        fields.addAll(PARTY_B);
        fields.addAll(List.of(
                f("signed_on", R.string.crm_contract_signed, "date", false),
                f("starts_on", R.string.crm_effective_date, "date", false),
                f("ends_on", R.string.crm_contract_end, "date", false),
                f("duties", R.string.crm_contract_duties, "multiline", false),
                f("compensation", R.string.crm_contract_compensation, "multiline", false),
                f("compensation_amount", R.string.crm_compensation_amount, "decimal", false),
                f("compensation_currency", R.string.crm_compensation_currency, "text", false),
                f("compensation_period", R.string.crm_compensation_period, "compensationPeriod", false),
                f("compensation_tax_basis", R.string.crm_compensation_tax_basis, "compensationTaxBasis", false),
                f("notes", R.string.crm_notes, "multiline", false)));
        return Collections.unmodifiableList(fields);
    }

    private static final List<Field> CONTRACT_FIELDS = contractFields();

    static Map<String,Object> callbackFollowDraft(Map<String,Object> plan){
        var draft=callbackDraft(plan);
        draft.put("callback_plan",draft.remove("id"));
        draft.put("original_at",draft.remove("next_at"));
        draft.put("original_action",draft.remove("next_action"));
        return draft;
    }

    static Map<String,Object> callbackDraft(Map<String,Object> plan) {
        var draft=new LinkedHashMap<String,Object>();
        for(String key:List.of("id","revision","next_at","next_action","channel","contact_id"))
            if(plan.get(key)!=null)draft.put(key,plan.get(key));
        String action=CrmData.text(plan.get("next_action"));
        if(!action.trim().isEmpty())draft.put("content",action);
        draft.put("occurred_at",CrmArchive.now().toString());
        return draft;
    }

    static boolean isCustomerBirthday(String kind,String key){
        return "customers".equals(kind)&&"birthday".equals(key);
    }

    public static List<Field> fields(String kind){switch(kind){
        case "customerMemberships":return List.of();
        case "collaborators":return List.of(f("collaborator_ids",R.string.crm_collaborators,"people",false));
        case "callback":return List.of(
                f("occurred_at",R.string.cf_callback_when,"datetime",true),
                f("channel",R.string.cf_callback_channel,"follow_channels",true),
                f("contact_id",R.string.cf_contact,"contacts",false),
                f("content",R.string.cf_callback_content,"multiline",true),
                f("outcome",R.string.cf_callback_outcome,"follow_outcomes",false));
        case "followups":return List.of(
                f("occurred_at",R.string.cf_when,"datetime",true),
                f("channel",R.string.cf_channel,"follow_channels",true),
                f("contact_id",R.string.cf_contact,"contacts",false),
                f("content",R.string.cf_body,"multiline",true),
                f("outcome",R.string.cf_outcome,"follow_outcomes",false),
                f("next_at",R.string.ca_optional,"datetime",false),
                f("next_action",R.string.ca_action_optional,"multiline",false));
        case "banquet":return List.of(
                f("occurred_on",R.string.cf_banquet_date,"date",false),
                f("venue",R.string.cf_venue,"text",false),
                f("guests",R.string.cf_guests,"decimal",false),
                f("notes",R.string.crm_notes,"multiline",false));
        case "customers":return List.of(
                f("name",R.string.crm_name,"text",true),f("kind",R.string.crm_customer_kind,"customerKind",true),
                f("owner_id",R.string.crm_owner,"person",false),
                f("phone",R.string.crm_phone,"text",false),f("wechat",R.string.cf_wechat,"text",false),
                f("preferences",R.string.cf_preferences,"multiline",false),
                f("email",R.string.crm_email,"text",false),f("city",R.string.cf_city,"text",false),
                f("address",R.string.crm_address,"text",false),f("birthday",R.string.cf_birthday,"date",false),
                f("birthday_calendar",R.string.cf_birthday_calendar,"birthdayCalendar",true),
                f("referrer",R.string.cf_referrer,"text",false),f("company",R.string.cf_company,"text",false),
                f("notes",R.string.crm_notes,"multiline",false),f("source",R.string.crm_source,"text",false),
                f("external_id",R.string.crm_external,"text",false));
        case "businesses":return List.of(f("name",R.string.crm_name,"text",true),f("kind",R.string.crm_business_kind,"businessKind",true),f("owner_id",R.string.crm_owner,"person",true),f("participant_ids",R.string.crm_participants,"people",false),f("customer_ids",R.string.crm_link_customers,"customers",false),f("task_ids",R.string.crm_link_tasks,"tasks",false),f("status",R.string.crm_status_label,"status",true),f("starts_on",R.string.crm_start,"date",false),f("ends_on",R.string.crm_end,"date",false),f("notes",R.string.crm_notes,"multiline",false));
        case "contacts":return List.of(f("name",R.string.ca_contact_name,"text",true),f("title",R.string.crm_contact_title,"text",false),f("phone",R.string.crm_phone,"text",false),f("email",R.string.crm_email,"text",false));
        case "memberships":return List.of(f("system_name",R.string.crm_system,"text",true),f("name",R.string.crm_name,"text",true),f("starts_on",R.string.crm_start,"date",false),f("ends_on",R.string.crm_end,"date",false),f("notes",R.string.crm_notes,"multiline",false));
        case "entitlements":return List.of(f("membership_id",R.string.crm_membership,"memberships",true),f("name",R.string.crm_name,"text",true),f("description",R.string.crm_notes,"multiline",false));
        case "services":return List.of(f("name",R.string.crm_name,"text",true),f("membership_id",R.string.crm_membership,"memberships",false),f("entitlement_id",R.string.crm_entitlement,"entitlements",false),f("occurred_on",R.string.crm_date,"date",true),f("status",R.string.crm_status_label,"serviceStatus",true),f("quantity",R.string.crm_quantity,"decimal",true),f("notes",R.string.crm_notes,"multiline",false));
        case "contracts":return CONTRACT_FIELDS;
        case "employees":return List.of(f("hired_on",R.string.crm_hired_on,"date",false),f("left_on",R.string.crm_left_on,"date",false),f("duties",R.string.crm_duties,"multiline",false),f("business_identity",R.string.crm_identity,"text",false));
        default:throw new IllegalArgumentException(kind);
    }}
    public static boolean validDates(Map<String,Object> form,String start,String end) {
        String first = CrmData.text(form.get(start));
        String last = CrmData.text(form.get(end));
        try { return first.isEmpty() || last.isEmpty() || !java.time.LocalDate.parse(last).isBefore(java.time.LocalDate.parse(first)); }
        catch (java.time.format.DateTimeParseException error) { return false; }
    }
    public static int limit(String kind,String key){switch(key){case "content":return 2000;case "next_action":return 300;case "preferences":return 500;case "guests":return 2;case "notes":return List.of("memberships","services","banquet").contains(kind)?1000:2000;case "duties":return 2000;case "party_a_name":return 160;case "party_b_gender":case "party_b_id_number":return 32;case "party_b_contact":return 80;case "party_b_address":return 300;case "compensation":return 1000;case "compensation_currency":return 3;case "description":return 1000;case "address":return 300;case "phone":return 32;case "email":case "external_id":return 128;case "source":return 64;case "business_identity":return 200;case "system_name":return 80;case "name":return List.of("businesses","services","contracts").contains(kind)?160:120;default:return 120;}}
    static String contactPath(long customer,long contact) {
        return "crm/customers/"+customer+"/contacts"+(contact>0?"/"+contact:"");
    }

    static Map<String,Object> contactDraft(Map<String,Object> draft) {
        var out=new LinkedHashMap<String,Object>();
        for(Field field:fields("contacts")) {
            String value=CrmData.text(draft.get(field.key)).trim();
            if(!value.isEmpty())out.put(field.key,value);
        }
        return out;
    }

    public static Map<String,Object> payload(String kind,Map<String,Object> form){var out=new LinkedHashMap<String,Object>();for(Field f:fields(kind))if(form.containsKey(f.key))out.put(f.key,form.get(f.key));
        if(kind.equals("customers") && CrmData.id(form.get("id"))==0 && "ENTERPRISE".equals(form.get("kind"))) {
            var contacts=new ArrayList<Map<String,Object>>();
            for(var draft:CrmData.rows(form.get("contact_drafts"))) {
                var contact=contactDraft(draft);
                if(!contact.isEmpty())contacts.add(contact);
            }
            if(!contacts.isEmpty())out.put("contacts",contacts);
        }
        if(kind.equals("followups")&&form.get("done_at")!=null){
            out.remove("next_at");
            out.remove("next_action");
        }
        if(kind.equals("banquet")){out.put("member_id",form.get("member_id"));out.put("used",true);}
        if(kind.equals("businesses")){if(form.containsKey("new_tasks"))out.put("new_tasks",CrmPreparedTasks.payload(form.get("new_tasks")));if(form.containsKey("context_task_id"))out.put("context_task_id",form.get("context_task_id"));if(Boolean.TRUE.equals(form.get("customer_context")))out.put("customer_context",true);}if(form.containsKey("revision"))out.put("revision",form.get("revision"));if((kind.equals("customers")||kind.equals("customerMemberships"))&&form.containsKey("membership_selections"))out.put("membership_selections",CrmMembershipSelections.payload(form.get("membership_selections")));if(kind.equals("customers")&&form.containsKey("birthday_basis"))out.put("birthday_basis",form.get("birthday_basis"));if(kind.equals("customers"))out.put("acknowledge_duplicate",Boolean.TRUE.equals(form.get("acknowledge_duplicate")));return out;}
}
