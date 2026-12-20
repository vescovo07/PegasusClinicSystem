package fm;

import java.io.*;
import java.time.*;
import java.util.*;
import jxl.*;
import jxl.write.Label;
import jxl.write.WritableSheet;
import jxl.write.WritableWorkbook;
import com.itextpdf.text.Document;
import com.itextpdf.text.Font;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.pdf.*;
import static fm.Rules.*;

final class FilesIO {
    static final String[] HEADER={"医生ID","姓名","科室","专长","密码","出诊时间"};

    // 每行一个号源。同一医生在同一批次的基础资料必须一致。
    static String read(Hospital h,byte[] bytes) throws Exception {
        Workbook book;
        try { book=Workbook.getWorkbook(new ByteArrayInputStream(bytes)); }
        catch(Exception e) { throw new IllegalArgumentException("请使用 Excel 97–2003 格式的 xls 文件"); }
        try {
            Sheet sheet=book.getSheet(0);
            check(sheet.getColumns()==6 && sheet.getRows()>1 && sheet.getRows()<=501,"须为 6 列，含 1–500 行数据");
            Map<String,List<String>> seen=new HashMap<>();
            for(int i=0;i<sheet.getRows();i++) {
                String[] row=new String[6];
                for(int j=0;j<6;j++) row[j]=sheet.getCell(j,i).getContents().trim();
                if(i==0) { check(Arrays.equals(row,HEADER),"表头不匹配，请下载模板"); continue; }
                try {
                    List<String> info=Arrays.asList(row).subList(0,5);
                    if(seen.putIfAbsent(row[0],info)==null)
                        h.doctor(row[0],row[1],row[2],row[3],row[4],false);
                    else check(seen.get(row[0]).equals(info),"同一医生资料不一致");
                    h.add(row[0],row[5]);
                } catch(Exception e) {
                    throw new IllegalArgumentException("第 "+(i+1)+" 行："+(e instanceof IllegalArgumentException?e.getMessage():"日期格式错误或医生、时段重复")+"，整批未写入");
                }
            }
            return "成功导入 "+seen.size()+" 位医生、"+(sheet.getRows()-1)+" 个号源";
        } finally { book.close(); }
    }

    static byte[] excel(List<String[]> rows) throws Exception {
        check(rows.size()<=65536,"记录过多，超过 xls 行数限制");
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        WritableWorkbook book=Workbook.createWorkbook(out);
        WritableSheet sheet=book.createSheet("飞马医院",0);
        for(int i=0;i<rows.size();i++)
            for(int j=0;j<rows.get(i).length;j++) {
                if(i==0) sheet.setColumnView(j,25);
                sheet.addCell(new Label(j,i,rows.get(i)[j]));
            }
        book.write();
        book.close();
        return out.toByteArray();
    }

    static byte[] sample() throws Exception {
        String day=LocalDate.now().plusDays(2).toString();
        return excel(Arrays.asList(HEADER,
            new String[]{"88000001","林知夏","康复医学科","运动损伤与术后康复","Demo8842",day+" 09:00"},
            new String[]{"88000001","林知夏","康复医学科","运动损伤与术后康复","Demo8842",day+" 09:30"},
            new String[]{"88000002","方远","眼科","青少年视力管理","Demo8822",day+" 10:00"}));
    }

    static byte[] export(List<Map<String,String>> records) throws Exception {
        List<String[]> rows=new ArrayList<>();
        rows.add(new String[]{"预约号","患者ID","医生ID","医生","科室","出诊时间","状态"});
        for(Map<String,String> r:records)
            rows.add(new String[]{r.get("aid"),r.get("pid"),r.get("did"),r.get("dname"),r.get("dept"),r.get("visit"),r.get("state")});
        return excel(rows);
    }

    static byte[] report(String month,List<Map<String,String>> records) throws Exception {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        Document doc=new Document();
        PdfWriter.getInstance(doc,out);
        BaseFont base=BaseFont.createFont("STSong-Light","UniGB-UCS2-H",false);
        Font title=new Font(base,19), body=new Font(base,11);
        doc.open();
        doc.add(new Paragraph("飞马星球医院    /    "+month+"    门诊月报",title));
        doc.add(new Paragraph("按出诊月份统计，共 "+records.size()+" 条记录。工作量按已完成数计算。\n ",body));
        for(String key:new String[]{"dept","did"}) {
            Map<String,int[]> counts=new TreeMap<>();
            for(Map<String,String> r:records) {
                String label=key.equals("dept")?r.get(key):r.get(key)+"  "+r.get("dname");
                int[] n=counts.computeIfAbsent(label,k->new int[3]);
                n[Arrays.asList("已预约","已完成","已取消").indexOf(r.get("state"))]++;
            }
            PdfPTable table=new PdfPTable(new float[]{3,1,1,1,1});
            table.setWidthPercentage(100);
            table.setSpacingAfter(22);
            for(String col:new String[]{key.equals("dept")?"科室":"医生","总预约","待诊","已完成","已取消"})
                table.addCell(new Paragraph(col,body));
            table.setHeaderRows(1);
            for(String label:counts.keySet()) {
                int[] n=counts.get(label);
                table.addCell(new Paragraph(label,body));
                table.addCell(""+(n[0]+n[1]+n[2]));
                for(int v:n) table.addCell(""+v);
            }
            doc.add(table);
        }
        if(records.isEmpty()) doc.add(new Paragraph("本月暂无预约。",body));
        doc.close();
        return out.toByteArray();
    }
}
