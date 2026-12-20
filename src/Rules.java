package fm;

import java.security.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

final class Rules {
    static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT);

    static void check(boolean ok,String error) {
        if(!ok) throw new IllegalArgumentException(error);
    }

    static String field(String value,int max,String name) {
        check(value!=null && !value.trim().isEmpty() && value.length()<=max,name+"必填，最多 "+max+" 字符");
        return value.trim();
    }

    static String digits(String value,int n) {
        check(value!=null && value.matches("[0-9]{"+n+"}"),"编号须为 "+n+" 位数字");
        return value;
    }

    static void adult(String card) {
        LocalDate birth=LocalDate.parse(digits(card,18).substring(6,14),DateTimeFormatter.BASIC_ISO_DATE);
        check(birth.getYear()>0 && !birth.plusYears(10).isAfter(LocalDate.now()),"注册须年满 10 周岁");
    }

    static String visit(String value) {
        return new Visit(value).futureTime();
    }

    static String hash(String password) throws Exception {
        check(password!=null && password.trim().length()>=4 && password.length()<=128,"密码须为 4 至 128 位");
        byte[] salt=new byte[16];
        new SecureRandom().nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt)+"."+derive(password,salt);
    }

    static boolean verify(String password,String stored) throws Exception {
        String[] pair=stored.split("[.]");
        return MessageDigest.isEqual(pair[1].getBytes("UTF-8"),
            derive(password,Base64.getDecoder().decode(pair[0])).getBytes("UTF-8"));
    }

    private static String derive(String password,byte[] salt) throws Exception {
        PBEKeySpec key=new PBEKeySpec(password.toCharArray(),salt,120000,256);
        return Base64.getEncoder().encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(key).getEncoded());
    }
}
