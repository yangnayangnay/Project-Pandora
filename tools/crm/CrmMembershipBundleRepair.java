import com.pandora.backend.crm.CrmMembershipBundles;
import java.sql.*;
import java.util.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

/** Explicit backed-up operator action. Uses the exact production bundle algorithm, never startup seeding. */
public final class CrmMembershipBundleRepair {
    static Map<String,Map<String,Integer>> snapshot(Connection db,boolean metadata)throws Exception{
        var result=new TreeMap<String,Map<String,Integer>>();
        try(var tables=db.createStatement().executeQuery("SELECT table_name FROM information_schema.tables WHERE table_schema='PUBLIC' AND table_type='BASE TABLE' ORDER BY table_name")){
            while(tables.next()){String table=tables.getString(1);var hashes=new TreeMap<String,Integer>();try(var rows=db.createStatement().executeQuery("SELECT * FROM \""+table+"\"")){while(rows.next()){var text=new StringBuilder();for(int i=1;i<=rows.getMetaData().getColumnCount();i++){String key=rows.getMetaData().getColumnName(i);if(!metadata&&(table.equals("CRM_MEMBERSHIPS")||table.equals("CRM_ENTITLEMENTS"))&&(key.equals("OPTION_ID")||key.equals("REVISION")))continue;String value=rows.getString(i);text.append(key).append(':').append(value==null?-1:value.length()).append(':').append(value).append(';');}String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.toString().getBytes(StandardCharsets.UTF_8)));hashes.merge(hash,1,Integer::sum);}}result.put(table,hashes);}
        }return result;
    }
    public static void main(String[] args)throws Exception{
        try(Connection db=DriverManager.getConnection(args[0],args[1],args[2])){db.setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);db.setAutoCommit(false);
            try{var before=snapshot(db,false);var bundles=new CrmMembershipBundles(db);var result=bundles.completeAll();var after=snapshot(db,false);
                for(var table:before.entrySet()){var current=after.get(table.getKey());for(var row:table.getValue().entrySet())if(current.getOrDefault(row.getKey(),0)<row.getValue())throw new IllegalStateException("Original row changed: "+table.getKey());if(!table.getKey().equals("CRM_ENTITLEMENTS")&&!table.getValue().equals(current))throw new IllegalStateException("Unrelated row inserted: "+table.getKey());}
                var full=snapshot(db,true);var repeat=bundles.completeAll();if(!full.equals(snapshot(db,true)))throw new IllegalStateException("Repeated repair changed data");
                if(result.added+result.boundMemberships+result.boundEntitlements+result.restored>0)try(var statement=db.prepareStatement("INSERT INTO audit_logs(operator_id,action,target_type,operation_type,detail,operation_content) VALUES((SELECT MIN(id) FROM users WHERE role='ADMIN' AND deleted=0 AND username<>'runtime-smoke-admin'),'crmMembershipBundleRepair','MEMBERSHIP','CRM_CHANGE',?,?)")){statement.setString(1,"按用户要求补齐会员全部对应权益；保留原资格、权益正文和实际交付记录。");statement.setString(2,result.toString());statement.executeUpdate();}
                db.commit();System.out.println("MEMBERSHIP_BUNDLES_COMPLETE "+result+" repeat_safe=true original_rows_retained=true service_records_unchanged=true");
            }catch(Exception error){db.rollback();throw error;}
        }
    }
}
