import io.github.phlima721bit.copiloto.Leitor;
public class Teste{
 static int f=0;
 static void t(String s,String app,double...w){Leitor.Oferta o=Leitor.ler(s,app,"");double[] g={o.valor,o.kmB,o.minB,o.km,o.min,o.nota};for(int i=0;i<6;i++)if(Math.abs(g[i]-w[i])>.001){f++;System.out.println("ERRO "+app+" "+java.util.Arrays.toString(g));return;}System.out.println("ok "+app);}
 public static void main(String[] a){
  t("15:24\n5G\nR$ 87,40\nUberX\nR$ 18,35\n★ 4,92 (321)\n6 min (2.1 km)\nRua A, Aterrado\nViagem de 22 min (9.4 km)\nAv. B, Centro\nAceitar","Uber",18.35,2.1,6,9.4,22,4.92);
  t("Comfort\nR$ 41,20\n+R$ 5,00 incluído\nR$ 1,98/km\n4,85\nA 12 minutos (5,3 km) de distância\nViagem de 1 h 5 min (48,2 km)\nViagem longa (45+ min)","Uber2",41.2,5.3,12,48.2,65,4.85);
  t("99Pop\nR$12,50\nR$ 1,69/km\n★4,8 · 120 corridas\n3min (850m)\nVila Rica\n14min (6,5km)\nJardim\nAceitar","99",12.5,.85,3,6.5,14,4.8);
  t("inDrive\nR$ 25\n2,4 km • 7 min\n10 km • 21 min","inDrive",25,2.4,7,10,21,0);
  t("Uber R$ 1.250,00 8 min (3 km) 5 h 10 min (390 km)","mil",1250,3,8,390,310,0);
  t("Boa tarde","nada",0,0,0,0,0,0);
  Leitor.Config c=new Leitor.Config();c.km=2;c.kmA=1.5;c.hora=30;c.horaA=20;c.nota=4.7;c.cid=12;c.est=16;c.preco=6;c.desgaste=.15;c.risco="Vila Rica";
  Leitor.Nota n=Leitor.avaliar(Leitor.ler("R$ 18,35\n6 min (2.1 km)\n22 min (9.4 km)","Uber",c.risco),c);System.out.printf("%s %.2f %.0f %.2f%n",n.cor,n.porKm,n.porHora,n.lucro);
  Leitor.Nota r=Leitor.avaliar(Leitor.ler("R$12,50\n3min (850m)\nVila Rica\n14min (6,5km)","99",c.risco),c);System.out.println(r.cor+" "+r.motivos);
  if(n.cor!='a'||r.cor!='r'||Math.abs(n.lucro-10.88)>.01)f++;System.out.println(f==0?"TUDO OK":"FALHAS "+f);if(f>0)System.exit(1);
 }}
