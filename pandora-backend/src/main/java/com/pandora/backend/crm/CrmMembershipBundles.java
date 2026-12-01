package com.pandora.backend.crm;

import java.sql.*;
import java.util.*;

/** Shared by transactional application writes and the explicitly authorized one-off repair tool. */
public final class CrmMembershipBundles {
    private final Connection db;
    public CrmMembershipBundles(Connection connection){db=connection;}
    public static final class Result {
        public int matched,added,boundMemberships,boundEntitlements,restored;
        public final List<Long> unidentified=new ArrayList<>(),ambiguous=new ArrayList<>();
        void merge(Result other){matched+=other.matched;added+=other.added;boundMemberships+=other.boundMemberships;boundEntitlements+=other.boundEntitlements;restored+=other.restored;unidentified.addAll(other.unidentified);ambiguous.addAll(other.ambiguous);}
        public String toString(){return "matched="+matched+" added="+added+" bound_memberships="+boundMemberships+" bound_entitlements="+boundEntitlements+" restored="+restored+" unidentified="+unidentified.size()+" ambiguous="+ambiguous.size();}
    }
    private List<Map<String,Object>> rows(String sql,Object...args)throws SQLException{try(var statement=db.prepareStatement(sql)){for(int i=0;i<args.length;i++)statement.setObject(i+1,args[i]);try(var result=statement.executeQuery()){var out=new ArrayList<Map<String,Object>>();while(result.next()){var row=new LinkedHashMap<String,Object>();for(int i=1;i<=result.getMetaData().getColumnCount();i++)row.put(result.getMetaData().getColumnLabel(i).toLowerCase(Locale.ROOT),result.getObject(i));out.add(row);}return out;}}}
    private int execute(String sql,Object...args)throws SQLException{try(var statement=db.prepareStatement(sql)){for(int i=0;i<args.length;i++)statement.setObject(i+1,args[i]);return statement.executeUpdate();}}
    private static long id(Object raw){return ((Number)raw).longValue();}
    public Result completeAll()throws SQLException{var result=new Result();for(var member:rows("SELECT id FROM crm_memberships ORDER BY id"))result.merge(complete(id(member.get("id"))));return result;}
    public Result complete(long membership)throws SQLException{
        var result=new Result();var members=rows("SELECT * FROM crm_memberships WHERE id=? FOR UPDATE",membership);if(members.isEmpty())return result;var member=members.get(0);Long option=member.get("option_id")==null?null:id(member.get("option_id"));
        if(option==null){var candidates=rows("SELECT id FROM crm_membership_options WHERE system_name=? AND name=?",member.get("system_name"),member.get("name"));if(candidates.size()!=1){result.unidentified.add(membership);return result;}option=id(candidates.get(0).get("id"));execute("UPDATE crm_memberships SET option_id=?,revision=revision+1 WHERE id=?",option,membership);result.boundMemberships++;}
        result.matched++;
        for(var definition:rows("SELECT * FROM crm_entitlement_options WHERE membership_option_id=? AND enabled=1 ORDER BY sort_order,id",option)){
            long definitionId=id(definition.get("id"));var assigned=rows("SELECT * FROM crm_entitlements WHERE membership_id=? AND option_id=? ORDER BY archived,id",membership,definitionId);
            if(!assigned.isEmpty()){var existing=assigned.get(0);if(id(existing.get("archived"))!=0){execute("UPDATE crm_entitlements SET archived=0,revision=revision+1 WHERE id=?",existing.get("id"));result.restored++;}continue;}
            var legacy=rows("SELECT * FROM crm_entitlements WHERE membership_id=? AND option_id IS NULL AND name=? ORDER BY archived,id",membership,definition.get("name"));
            if(legacy.size()>1){result.ambiguous.add(membership);continue;}
            if(legacy.size()==1){execute("UPDATE crm_entitlements SET option_id=?,archived=0,revision=revision+1 WHERE id=?",definitionId,legacy.get(0).get("id"));result.boundEntitlements++;continue;}
            execute("INSERT INTO crm_entitlements(customer_id,membership_id,option_id,name,description) VALUES(?,?,?,?,?)",member.get("customer_id"),membership,definitionId,definition.get("name"),definition.get("description"));result.added++;
        }
        return result;
    }
}
