using Microsoft.Xna.Framework;
using System.Text.Json.Serialization;

public enum Kind {
    Подвеска,Каток,Звезда,Направляющее,Лента,Крыло,Экран,
    Днище,Борт,Лоб,Корма,Крыша,Перегородка,Надстройка,
    Мотор,Трансмиссия,Бак,Радиатор,Аккумулятор,Экипаж,Укладка,Прибор,
    Погон,Привод,Башня,Рубка,Ниша,Маска,Башенка,Люк,
    Ствол,Кожух,Насадка,Спарка,Модуль,
    Фара,Решетка,Выхлоп,Антенна,Трос,Ящик,Поручень,Трак,Болт,Накладка,Полоса,Номер,Эмблема,Пулемет,Ракетница
}
public readonly record struct Price(int P,int G,int E)
{
    public static Price operator +(Price a,Price b)=>new(a.P+b.P,a.G+b.G,a.E+b.E);
    public override string ToString()=>$"{P}С {G}Ш {E}М";
    public static Price Old(int i)=>new(Factory.CostAt(i,0),Factory.CostAt(i,1),Factory.CostAt(i,2));
}
public record Paint(int Color=0,int Pattern=0,int Scale=5,int Angle=0,int Wear=0);
public class Part
{
    public int Id,Parent,Group,Layer,X,Y,Z,L=12,W=10,H=6,Angle,Slope,Armor=1,Material,
        Cylinders=4,Bore=76,Style,Sector=180,Number=1,Classic=-1;
    public Paint Paint=new();
    public Kind K;
    public List<Vector2> Points=new(),Profile=new();
    public int FrontInset,RearInset,TopInset;
    public List<int> Mounts=new();
    [JsonIgnore] public string Name=>Classic>=0?Factory.Parts[Classic]:K.ToString().ToUpperInvariant();
    [JsonIgnore] public bool Gun=>K is Kind.Ствол or Kind.Спарка;
    [JsonIgnore] public bool Wheel=>K is Kind.Каток or Kind.Звезда or Kind.Направляющее;
    [JsonIgnore] public bool Inside=>K is >=Kind.Мотор and <=Kind.Прибор;
    [JsonIgnore] public Vector2 Pos=>new(X,Y);
    [JsonIgnore] public float Width=>Gun?W+Bore/10f:W;
    public IEnumerable<int> Dependencies()=>Parent==0?Mounts:Mounts.Append(Parent);
    public Part Copy(){
        var p=(Part)MemberwiseClone();p.Points=new(Points);p.Profile=new(Profile);p.Mounts=new(Mounts);return p;
    }
    public void Mirror(){
        Y=-Y; Angle=-Angle;
        Points=Points.Select(v=>new Vector2(v.X,-v.Y)).ToList();
    }
}
public class Plan
{
    public string Name="ПРОЕКТ";
    public List<Part> Parts=new();
    public Dictionary<int,Price> Paid=new();
    public Dictionary<int,int> Work=new();
    public int Next=1;
    public Part Find(int id)=>Parts.Find(p=>p.Id==id);
    public Plan Copy()=>new(){Name=Name,Parts=Parts.Select(p=>p.Copy()).ToList(),Next=Next};
    public Part Add(Kind k,int x,int y,int z,int l,int w,int h,int parent=0,int layer=0){
        var p=new Part{K=k,Id=Next++,X=x,Y=y,Z=z,L=l,W=w,H=h,Parent=parent,Layer=layer,
            Paint=new(k<=Kind.Лента?2:k>=Kind.Фара?3:0)};
        Parts.Add(p);return p;
    }
    public Part Duplicate(Part p,bool mirror){
        var q=p.Copy();q.Id=Next++;q.Classic=-1;
        if(mirror)q.Mirror();else q.Y+=(int)q.Width+2;
        Parts.Add(q);return q;
    }
    public void Row(int side,int count,int radius=6){
        int y=side*33;
        var mount=Add(Kind.Подвеска,0,y,5,96,10,4);
        var belt=new Part();
        for(int i=0;i<count;i++){
            var w=Add(i==0?Kind.Звезда:i==count-1?Kind.Направляющее:Kind.Каток,
                -43+86*i/(count-1),y,0,2*radius,8,2*radius,mount.Id,1);
            w.Group=mount.Id;belt.Mounts.Add(w.Id);
        }
        var track=Add(Kind.Лента,0,y,0,102,14,14,mount.Id,2);
        track.Mounts=belt.Mounts;
    }
    public static Plan Sample(int n){
        if(n==0)return Classic();
        var d=new Plan{Name=new[]{"","РАЗВЕДЧИК","ДВЕ БАШНИ","САУ","КОМЕТА"}[n]};
        var b=d.Add(Kind.Днище,0,0,6,104,54,18);
        if(n==4)b.Points=[new(-50,-27),new(10,-16),new(72,0),new(10,16),new(-50,27),new(-40,0)];
        d.Row(-1,7);d.Row(1,7);
        d.Add(Kind.Мотор,-31,0,7,16,14,10,b.Id,1);
        foreach(int x in n==2?new[]{-20,20}:new[]{10}){
            var t=n==3?b:d.Add(Kind.Башня,x,0,24,36,32,14,b.Id,3);
            d.Add(Kind.Ствол,x+Math.Sign(x)*29,0,n==3?14:28,44,2,6,t.Id,4).Angle=x<0?180:0; if(n==3)d.Parts.Last().Bore=122;
        }
        return d;
    }
    static Plan Classic(){
        var d=new Plan{Name="КЛАССИКА"};
        void A(Kind k,int x,int y,int z,int l,int w,int h,int parent=0){
            int i=d.Parts.Count;
            var p=d.Add(k,x,y,z,l,w,h,parent,i);
            p.Classic=i;
        }
        foreach(int s in new[]{-1,1})A(Kind.Подвеска,4,s*34,0,96,10,12);
        foreach(int s in new[]{-1,1})A(Kind.Звезда,-47,s*34,0,14,12,14,s<0?1:2);
        foreach(int s in new[]{-1,1})A(Kind.Лента,-1,s*34,0,108,14,14,s<0?3:4);
        foreach(int s in new[]{-1,1})A(Kind.Крыло,0,s*32,14,112,10,3,s<0?5:6);
        A(Kind.Днище,0,0,6,104,54,18);
        foreach(int s in new[]{-1,1})A(Kind.Борт,0,s*23,7,100,10,17,9);
        A(Kind.Лоб,45,0,7,16,48,17,9);
        A(Kind.Корма,-47,0,7,12,48,17,9);
        A(Kind.Крыша,9,0,24,66,44,2,9);
        A(Kind.Люк,34,0,26,16,18,3,14);
        A(Kind.Фара,49,-19,24,6,6,5,12);
        foreach(int s in new[]{-1,1})A(Kind.Мотор,-34,s*11,8,22,14,12,9);
        A(Kind.Трансмиссия,-48,0,7,6,22,10,9);
        A(Kind.Радиатор,-18,0,7,8,36,15,9);
        A(Kind.Крыша,-35,0,24,28,40,2,9);
        A(Kind.Выхлоп,-51,12,18,12,7,5,13);
        A(Kind.Погон,4,0,26,42,42,2,14);
        A(Kind.Привод,4,0,28,24,24,2,23);
        A(Kind.Башня,4,0,30,48,42,16,24);
        A(Kind.Маска,29,0,33,16,20,10,25);
        A(Kind.Ствол,57,0,34,48,2,7,26);
        A(Kind.Крыша,4,0,46,42,34,2,25);
        A(Kind.Люк,-5,0,48,18,18,3,28);
        A(Kind.Эмблема,15,0,48,10,10,1,28);
        return d;
    }
}



