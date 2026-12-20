package fm;

import java.util.*;
import java.util.concurrent.*;
import java.time.*;
import static fm.Rules.*;

/** 独立内存库，不读取线上数据。 */
public class Checks {
    interface Attempt { void run() throws Exception; }

    static void reject(String code,Attempt attempt) throws Exception {
        try { attempt.run(); }
        catch(IllegalArgumentException e) {
            if(code.equals("R12") && !e.getMessage().contains("无法取消")) throw e;
            System.out.println(code+" OK "+e.getMessage()); return; }
        throw new AssertionError(code);
    }

    static Map<String,String> fields(String... pairs) {
        Map<String,String> m=new HashMap<>();
        for(int i=0;i<pairs.length;i+=2) m.put(pairs[i],pairs[i+1]);
        return m;
    }

    static boolean book(String pid,Map<String,String> slot) throws Exception {
        try(Db db=new Db()) {
            new Hospital(db).patient("book",pid,slot);
            db.commit();
            return true;
        } catch(IllegalArgumentException e) {
            if(!e.getMessage().contains("占用")) throw e;
            return false;
        }
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("fm.test","true");
        String time=LocalDate.now().plusDays(1)+" 08:30";
        try(Db db=new Db()) {
            db.initialize();
            Hospital h=new Hospital(db);
            reject("R1",()->digits("123",10));
            reject("R2",()->digits("1234567A",8));
            reject("R3",()->adult("123"));
            Map<String,String> profile=fields("pname","明","sex","M","phone","123","password","test");
            reject("R4",()->h.profile(profile,null));
            profile.put("phone","13800000000");
            profile.put("sex","X");
            reject("R5",()->h.profile(profile,null));
            profile.put("sex","F");
            reject("R6",()->hash("abc"));
            for(int limit:new int[]{20,30,200})
                reject("R7",()->field(String.join("",Collections.nCopies(limit+1,"字")),limit,"文本"));
            reject("R8",()->adult("110100"+LocalDate.now().minusYears(9).toString().replace("-","")+"0001"));
            adult("110100"+LocalDate.now().minusYears(10).toString().replace("-","")+"0001");
            for(int i=0;i<8;i++) {
                profile.put("pid","100000000"+i);
                profile.put("card","11010020000101000"+i);
                h.profile(profile,null);
            }
            for(int i=0;i<2;i++) {
                h.doctor("2000000"+i,"医生","内科","门诊","test",false);
                h.add("2000000"+i,time);
            }
            db.commit();
            Map<String,String> slot=db.one("SELECT * FROM schedule WHERE sid=1");
            ExecutorService pool=Executors.newFixedThreadPool(8);
            List<Future<Boolean>> futures=new ArrayList<>();
            CountDownLatch start=new CountDownLatch(1);
            for(int i=0;i<8;i++) {
                String pid="100000000"+i;
                futures.add(pool.submit(()->{start.await();return book(pid,slot);}));
            }
            pool.shutdown();
            start.countDown();
            int won=0;
            for(Future<Boolean> result:futures) if(result.get()) won++;
            if(won!=1) throw new AssertionError("R11");
            System.out.println("R11 OK "+won+"/8");
            Map<String,String> row=db.one("SELECT * FROM appointment");
            String pid=row.get("pid");
            digits(row.get("aid"),12);
            reject("R10",()->h.patient("book",pid,db.one("SELECT * FROM schedule WHERE sid=2")));
            reject("R13",()->h.patient("profile",pid,profile));
            reject("R14",()->h.admin("delete",slot));
            reject("R15",()->h.patient("unknown",pid,slot));
            reject("R15",()->field("",20,"姓名"));
            reject("R15",()->h.admin("delete",fields("sid","1a")));
            h.patient("cancel",pid,row);
            h.patient("book",pid,slot);
            Map<String,String> next=db.one("SELECT * FROM appointment WHERE live_slot=1");
            check(!next.get("aid").equals(row.get("aid")),"R9");
            System.out.println("R9 OK "+row.get("aid")+" "+digits(next.get("aid"),12));
            // 仅在隔离库中模拟即将开诊及已经结束。
            db.update("UPDATE schedule SET visit=? WHERE sid=1",LocalDateTime.now().plusMinutes(5).format(TIME));
            reject("R12",()->h.patient("cancel",pid,next));
            db.update("UPDATE schedule SET visit=? WHERE sid=1",LocalDateTime.now().minusHours(1).format(TIME));
            h.complete();
            h.patient("close",pid,slot);
            db.commit();
            String[] item={"88888888","林","科","专长","pass",time};
            byte[] bad=FilesIO.excel(Arrays.asList(FilesIO.HEADER,item,item));
            try(Db other=new Db()) {
                reject("XLS",()->FilesIO.read(new Hospital(other),bad));
            }
            check(db.rows("SELECT * FROM doctor WHERE did='88888888'").isEmpty(),"回滚失败");
            System.out.println("PASS");
        }
    }
}

