package fm;

import java.util.*;
import java.time.*;
import static fm.Rules.*;

final class Hospital {
    private final Db db;
    Hospital(Db db) { this.db=db; }

    static final String HISTORY="SELECT a.aid,a.pid,a.dname,a.dept,s.did,s.visit,a.state FROM appointment a JOIN schedule s ON s.sid=a.sid ";
    static final String SLOTS="SELECT s.sid,s.did,s.visit,CASE WHEN a.aid IS NULL THEN '可预约' ELSE '已约满' END availability FROM schedule s LEFT JOIN appointment a ON a.live_slot=s.sid ";

    private static String slotId(Map<String,String> p) {
        String id=p.get("sid");
        check(id!=null && id.matches("[1-9][0-9]{0,17}"),"排班编号无效");
        return id;
    }

    void complete() throws Exception {
        db.update("UPDATE appointment SET state='已完成',live_slot=NULL,live_time=NULL WHERE state='已预约' AND sid IN (SELECT sid FROM schedule WHERE visit<=?)",
            LocalDateTime.now().minusMinutes(Visit.DURATION_MINUTES).format(TIME));
    }

    void profile(Map<String,String> p,String user) throws Exception {
        PatientProfile info=new PatientProfile(p);
        if(user==null) {
            adult(p.get("card"));
            db.update("INSERT INTO patient(pid,card,pname,phone,sex,secret) VALUES(?,?,?,?,?,?)",
                digits(p.get("pid"),10),p.get("card"),info.name,info.phone,info.sex,hash(p.get("password")));
        } else {
            check(!p.containsKey("pid")&&!p.containsKey("card"),"患者 ID 和身份 ID 不可修改");
            db.update("UPDATE patient SET pname=?,phone=?,sex=? WHERE pid=?",info.name,info.phone,info.sex,user);
            if(!p.getOrDefault("password","").isEmpty())
                db.update("UPDATE patient SET secret=? WHERE pid=?",hash(p.get("password")),user);
        }
    }

    Object patient(String action,String pid,Map<String,String> p) throws Exception {
        // 先锁患者，再锁排班。注销、抢号与同一患者的多次提交按此顺序串行化。
        Map<String,String> self=db.one("SELECT pid,card,pname,phone,sex FROM patient WHERE pid=? AND active=1 FOR UPDATE",pid);
        switch(action) {
            case "profile": profile(p,pid); return "资料已更新";
            case "close":
                check(db.rows("SELECT aid FROM appointment WHERE pid=? AND state='已预约'",pid).isEmpty(),"尚有未结束的预约");
                db.update("UPDATE patient SET active=0 WHERE pid=?",pid);
                return "账号已注销";
            case "book":
                String sid=slotId(p);
                Map<String,String> slot=db.one("SELECT did,visit FROM schedule WHERE sid=? AND visit=? AND did=? FOR UPDATE",
                    sid,p.get("visit"),p.get("did"));
                String time=visit(slot.get("visit"));
                check(db.rows("SELECT aid FROM appointment WHERE live_slot=? OR live_time=?",sid,pid+"@"+time).isEmpty(),"号源已占用或您在同一时段已有预约");
                db.update("INSERT INTO appointment(pid,sid,state,live_slot,live_time,dept,dname) SELECT ?,?,'已预约',?,?,dept,dname FROM doctor WHERE did=?",
                    pid,sid,sid,pid+"@"+time,slot.get("did"));
                return "预约成功 · "+db.one("SELECT aid FROM appointment WHERE live_slot=?",sid).get("aid");
            case "cancel":
                String aid=digits(p.get("aid"),12);
                String start=db.one(HISTORY+"WHERE a.aid=? AND a.pid=? AND a.state='已预约' FOR UPDATE",aid,pid).get("visit");
                new Visit(start).requireCancelable();
                db.update("UPDATE appointment SET state='已取消',live_slot=NULL,live_time=NULL WHERE aid=?",aid);
                return "预约已取消，号源已释放";
            case "home":
                Map<String,Object> data=catalog();
                data.put("self",self);
                data.put("history",db.rows(HISTORY+"WHERE a.pid=? ORDER BY a.aid DESC",pid));
                return data;
            default: throw new IllegalArgumentException("未知患者操作");
        }
    }

    private Map<String,Object> catalog() throws Exception {
        Map<String,Object> data=new HashMap<>();
        data.put("doctors",db.rows("SELECT did,dname,dept,specialty FROM doctor ORDER BY did"));
        data.put("slots",db.rows(SLOTS+"WHERE s.visit>? ORDER BY s.visit",LocalDateTime.now().format(TIME)));
        return data;
    }

    void doctor(String id,String name,String dept,String specialty,String password,boolean edit) throws Exception {
        Doctor doctor=new Doctor(id,name,dept,specialty);
        if(edit) {
            db.one("SELECT did FROM doctor WHERE did=? FOR UPDATE",id);
            db.update("UPDATE doctor SET dname=?,dept=?,specialty=? WHERE did=?",doctor.name,doctor.department,doctor.specialty,doctor.id);
            if(!password.isEmpty()) db.update("UPDATE doctor SET secret=? WHERE did=?",hash(password),id);
        } else db.update("INSERT INTO doctor(did,dname,dept,specialty,secret) VALUES(?,?,?,?,?)",doctor.id,doctor.name,doctor.department,doctor.specialty,hash(password));
    }

    void add(String did,String time) throws Exception {
        db.update("INSERT INTO schedule(did,visit) VALUES(?,?)",digits(did,8),visit(time));
    }

    Object admin(String action,Map<String,String> p) throws Exception {
        String did=p.get("did"),sid=p.get("sid");
        switch(action) {
            case "home": return catalog();
            case "create": case "edit":
                doctor(did,p.get("dname"),p.get("dept"),p.get("specialty"),p.getOrDefault("password",""),action.equals("edit"));
                return "医生信息已保存";
            case "remove":
                db.update("DELETE FROM doctor WHERE did=?",digits(did,8));
                return "医生已删除";
            case "add": add(did,p.get("visit")); return "排班已添加";
            case "change": case "delete":
                db.one("SELECT sid FROM schedule WHERE sid=? FOR UPDATE",slotId(p));
                check(db.rows("SELECT aid FROM appointment WHERE sid=?",sid).isEmpty(),"已有预约历史，请保留原排班并另建号源");
                if(action.equals("change")) db.update("UPDATE schedule SET visit=? WHERE sid=?",visit(p.get("visit")),sid);
                else db.update("DELETE FROM schedule WHERE sid=?",sid);
                return "排班已更新";
            case "import": return FilesIO.read(this,Base64.getDecoder().decode(p.get("file")));
            case "xls": case "pdf": case "preview":
                String month=YearMonth.parse(p.get("month")).toString();
                List<Map<String,String>> records=db.rows(HISTORY+"WHERE s.visit LIKE ? ORDER BY s.visit,a.aid",month+"%");
                if(action.equals("preview")) return records;
                return action.equals("xls")?FilesIO.export(records):FilesIO.report(month,records);
            default: throw new IllegalArgumentException("未知管理操作");
        }
    }
}

