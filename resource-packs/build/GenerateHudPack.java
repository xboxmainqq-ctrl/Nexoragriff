import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.zip.*;
import javax.imageio.ImageIO;

public class GenerateHudPack {
  static final int CELL=32;
  public static void main(String[] args) throws Exception {
    BufferedImage atlas=new BufferedImage(512,512,BufferedImage.TYPE_INT_ARGB);
    Graphics2D root=atlas.createGraphics();
    root.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
    // One glyph page, E0 (U+E000..U+E0FF). The other NEXORA packs use E2 (Beasts), E3..F7 (clan prefixes, rank
    // letters) and F8 (rank letters spill into it), so only E0/E1 are free. Row 0 = icons U+E000..E008,
    // row 1 = wordmark U+E010..E017 (N E X O R A with a smooth RGB gradient, then two sparkles).
    for(int i=0;i<9;i++) draw(root,i);
    for(int i=0;i<8;i++) drawWord(root,i,16+i);
    root.dispose();
    BufferedImage icon=new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);
    Graphics2D g=icon.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
    g.setPaint(new GradientPaint(0,0,new Color(7,19,34),256,256,new Color(24,30,51)));
    g.fillRect(0,0,256,256);
    g.setColor(new Color(24,183,219)); g.setStroke(new BasicStroke(3)); g.drawRoundRect(7,7,242,242,24,24);
    g.setColor(new Color(216,155,58)); g.setStroke(new BasicStroke(2)); g.drawRoundRect(14,14,228,228,20,20);
    Polygon crystal=new Polygon(new int[]{128,170,150,106,86},new int[]{25,89,149,149,89},5);
    g.setColor(new Color(20,160,204)); g.fillPolygon(crystal);
    g.setColor(new Color(174,247,255)); g.drawPolygon(crystal);
    g.setColor(new Color(100,224,243)); g.fillPolygon(new Polygon(new int[]{128,128,86},new int[]{25,149,89},3));
    g.setColor(new Color(246,198,107)); g.setStroke(new BasicStroke(3)); g.drawArc(65,48,126,126,205,130);
    g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,35)); g.setColor(new Color(0,0,0,150)); g.drawString("NEXORA",42,204);
    g.setPaint(new GradientPaint(42,168,Color.WHITE,215,205,new Color(86,222,255))); g.drawString("NEXORA",39,200);
    g.dispose();

    String manifest="""
    {"format_version":2,"header":{"name":"NEXORA HUD Icons","description":"Цветные значки, эмблема и градиентное название NEXORA для скорборда","uuid":"f1a15a3a-5645-4f8c-81c4-685fd767a47b","version":[1,5,1],"min_engine_version":[1,20,0]},"modules":[{"type":"resources","uuid":"5db14b88-aa9d-4be6-a476-b92c5e349f44","version":[1,5,1]}]}
    """;
    String readme="NEXORA HUD Icons v1.5.1\nOne glyph page, stored in both textures/font/glyph_E0.png and font/glyph_E0.png (identical copies, the same layout as NEXORA_Beasts_RP). 256x256, 16x16 cells of 16x16 pixels. Page E0 is not used by the Beasts (E2..F7), Rank Badges (E2) or older HUD packs.\nU+E000 player, E001 rank, E002 coins, E003 NexCoins, E004 kills, E005 deaths, E006 combat, E007 online, E008 NEXORA emblem.\nU+E010..E015 gradient wordmark N E X O R A, E016 left sparkle, E017 right sparkle.\nActivate this resource pack in Minecraft Bedrock. Remove older versions first (1.1.x-1.5.0).\n";
    Path out=Path.of("resource-packs/NEXORA_HUD_Icons.mcpack");
    Files.createDirectories(out.getParent());
    try(ZipOutputStream z=new ZipOutputStream(Files.newOutputStream(out))){
      put(z,"manifest.json",manifest.getBytes(StandardCharsets.UTF_8));
      put(z,"README.txt",readme.getBytes(StandardCharsets.UTF_8));
      // Bedrock glyph pages are 256x256 (16x16 cells of 16px). The art is drawn at 2x and averaged down, which keeps edges smooth.
      putPng(z,"pack_icon.png",icon); BufferedImage sheet=half(atlas); putPng(z,"textures/font/glyph_E0.png",sheet); putPng(z,"font/glyph_E0.png",sheet); // both folders, exactly like NEXORA_Beasts_RP
    }
    System.out.println("Generated "+out+" ("+Files.size(out)+" bytes)");
  }
  // Halves an image with a 2x2 box filter that weights colours by alpha, so transparent edges do not turn dark.
  static BufferedImage half(BufferedImage s){
    int w=s.getWidth()/2,h=s.getHeight()/2;
    BufferedImage o=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
    for(int y=0;y<h;y++) for(int x=0;x<w;x++){
      long a=0,r=0,g=0,b=0;
      for(int dy=0;dy<2;dy++) for(int dx=0;dx<2;dx++){
        int p=s.getRGB(2*x+dx,2*y+dy),pa=p>>>24;
        a+=pa; r+=(long)((p>>16)&255)*pa; g+=(long)((p>>8)&255)*pa; b+=(long)(p&255)*pa;
      }
      if(a==0){o.setRGB(x,y,0);continue;}
      o.setRGB(x,y,((int)(a/4)<<24)|((int)(r/a)<<16)|((int)(g/a)<<8)|(int)(b/a));
    }
    return o;
  }
  static void put(ZipOutputStream z,String n,byte[] b)throws IOException{z.putNextEntry(new ZipEntry(n));z.write(b);z.closeEntry();}
  static void putPng(ZipOutputStream z,String n,BufferedImage i)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();ImageIO.write(i,"png",b);put(z,n,b.toByteArray());}
  // Gradient of the wordmark: from the first colour (left) to the second one (right). Change these to recolour it.
  static final Color GRAD_FROM=new Color(0,229,255);
  static final Color GRAD_TO=new Color(176,75,255);
  static Color lerp(Color a,Color b,float t){
    return new Color(Math.round(a.getRed()+(b.getRed()-a.getRed())*t),Math.round(a.getGreen()+(b.getGreen()-a.getGreen())*t),Math.round(a.getBlue()+(b.getBlue()-a.getBlue())*t));
  }
  // Letters are drawn as thick rounded strokes so the result does not depend on fonts installed on the build machine.
  // index = which letter/sparkle (0..7), cell = position on the page (row-major, 16 per row).
  static void drawWord(Graphics2D root,int index,int cell){
    Graphics2D g=(Graphics2D)root.create((cell%16)*CELL,(cell/16)*CELL,CELL,CELL);
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);
    java.awt.geom.Path2D.Float p=new java.awt.geom.Path2D.Float();
    if(index<6){
      switch(index){
        case 0 -> {p.moveTo(7,27);p.lineTo(7,5);p.lineTo(25,27);p.lineTo(25,5);}                       // N
        case 1 -> {p.moveTo(25,5);p.lineTo(8,5);p.lineTo(8,27);p.lineTo(25,27);p.moveTo(8,16);p.lineTo(22,16);} // E
        case 2 -> {p.moveTo(6,5);p.lineTo(26,27);p.moveTo(26,5);p.lineTo(6,27);}                       // X
        case 3 -> p.append(new java.awt.geom.Ellipse2D.Float(6,5,20,22),false);                        // O
        case 4 -> {p.moveTo(8,27);p.lineTo(8,5);p.lineTo(19,5);p.curveTo(28,5,28,16,19,16);p.lineTo(8,16);p.moveTo(17,16);p.lineTo(26,27);} // R
        default -> {p.moveTo(5,27);p.lineTo(16,5);p.lineTo(27,27);p.moveTo(10,19);p.lineTo(22,19);}    // A
      }
      float t0=index/6f,t1=(index+1)/6f;
      g.setColor(new Color(8,16,36,215));
      g.setStroke(new BasicStroke(8.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
      g.draw(p);
      g.setPaint(new GradientPaint(0,0,lerp(GRAD_FROM,GRAD_TO,t0),CELL,0,lerp(GRAD_FROM,GRAD_TO,t1)));
      g.setStroke(new BasicStroke(5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
      g.draw(p);
    } else {
      // Four-pointed sparkle: left one takes the first gradient colour, right one the last.
      Color base=lerp(index==6?GRAD_FROM:GRAD_TO,Color.WHITE,0.35f);
      for(int i=0;i<8;i++){
        double a=Math.PI/4*i-Math.PI/2,r=(i%2==0)?12:3.5;
        float x=(float)(16+Math.cos(a)*r),y=(float)(16+Math.sin(a)*r);
        if(i==0) p.moveTo(x,y); else p.lineTo(x,y);
      }
      p.closePath();
      g.setColor(new Color(8,16,36,215));
      g.setStroke(new BasicStroke(3f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
      g.draw(p);
      g.setColor(base);
      g.fill(p);
      g.setColor(Color.WHITE);
      g.fillOval(14,14,4,4);
    }
    g.dispose();
  }
  static void draw(Graphics2D root,int index){
    Graphics2D g=(Graphics2D)root.create((index%16)*CELL,(index/16)*CELL,CELL,CELL);
    g.setStroke(new BasicStroke(2,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
    switch(index){
      case 0 -> {g.setColor(new Color(102,217,255));g.fillOval(10,3,12,12);g.setColor(Color.WHITE);g.drawOval(10,3,12,12);g.setColor(new Color(19,143,181));g.fillRoundRect(6,17,20,13,5,5);}
      case 1 -> {Polygon p=new Polygon(new int[]{16,28,26,16,6,4},new int[]{2,7,20,30,20,7},6);g.setColor(new Color(217,154,40));g.fillPolygon(p);g.setColor(new Color(29,96,125));g.fillPolygon(new Polygon(new int[]{16,24,22,16,10,8},new int[]{6,9,19,25,19,9},6));g.setColor(new Color(125,231,255));g.drawLine(16,7,16,24);}
      case 2 -> {g.setColor(new Color(181,106,10));g.fillOval(3,3,26,26);g.setColor(new Color(255,197,51));g.fillOval(6,6,20,20);g.setColor(new Color(138,74,0));g.setFont(new Font("SansSerif",Font.BOLD,17));g.drawString("$",10,22);}
      case 3 -> {Polygon p=new Polygon(new int[]{16,27,22,11,5},new int[]{2,11,27,27,11},5);g.setColor(new Color(21,153,208));g.fillPolygon(p);g.setColor(new Color(197,251,255));g.drawPolygon(p);g.setColor(new Color(108,235,255));g.fillPolygon(new Polygon(new int[]{16,16,5},new int[]{2,27,11},3));}
      case 4 -> {g.setColor(new Color(244,247,250));g.setStroke(new BasicStroke(4));g.drawLine(6,5,25,25);g.drawLine(26,5,7,25);g.setColor(new Color(245,196,107));g.setStroke(new BasicStroke(3));g.drawLine(4,4,11,4);g.drawLine(21,27,28,27);}
      case 5 -> {g.setColor(new Color(233,238,243));g.fillOval(6,3,20,20);g.fillRect(10,17,12,10);g.setColor(new Color(38,55,70));g.fillOval(10,11,5,5);g.fillOval(18,11,5,5);g.fillPolygon(new int[]{16,14,18},new int[]{16,20,20},3);}
      case 6 -> {g.setColor(new Color(232,91,74));g.fillOval(5,6,22,22);g.setColor(new Color(255,194,167));g.drawOval(5,6,22,22);g.setColor(new Color(244,182,94));g.fillRect(13,2,6,5);g.setColor(Color.WHITE);g.drawLine(16,17,16,10);g.drawLine(16,17,22,20);}
      case 7 -> {g.setColor(new Color(140,235,105));g.fillOval(4,6,9,9);g.setColor(new Color(73,199,122));g.fillOval(18,6,9,9);g.setColor(new Color(57,157,90));g.fillRoundRect(2,17,13,12,4,4);g.setColor(new Color(36,125,84));g.fillRoundRect(16,17,14,12,4,4);}
      case 8 -> {g.setColor(new Color(216,155,58));g.drawOval(3,3,26,26);Polygon p=new Polygon(new int[]{16,22,16,10},new int[]{3,13,27,13},4);g.setColor(new Color(22,184,216));g.fillPolygon(p);g.setColor(new Color(201,250,255));g.drawPolygon(p);g.setColor(new Color(246,198,107));g.drawLine(4,16,28,16);}
    }
    g.dispose();
  }
}