public record Issue(int Id,string Text,bool Critical=true);
public static class Balance
{
    public static float Volume(Part p)=>Shape.Area(p)*p.H*(1-p.Slope/100f);
    public static float Mass(Part p)=>Volume(p)*p.Armor*(p.Material switch{1=>.65f,2=>1.35f,_=>1})/1000;
    static readonly Plan original=Plan.Sample(0);
    static int Steel(Part p)=>1+(int)(Mass(p)/10)+(p.Gun?p.Bore/40:0);
    public static Price Cost(Part p){
        if(p.Classic<0)return new(Steel(p),p.K is Kind.Звезда or Kind.Привод or Kind.Трансмиссия?1:0,p.K==Kind.Мотор?1:0);
        var old=Price.Old(p.Classic);
        return old with{P=old.P+Math.Max(0,Steel(p)-Steel(original.Parts[p.Classic]))};
    }
    public static float Speed(Plan d)=>300f*d.Parts.Where(p=>p.K==Kind.Мотор).Sum(p=>p.Cylinders)/(20+d.Parts.Sum(Mass));
    public static Price Total(IEnumerable<Part> parts)=>parts.Aggregate(new Price(),(sum,p)=>sum+Cost(p));
    static int CompartmentHeight(Plan d,Part p)=>p.K==Kind.Днище
        ?d.Parts.Where(q=>q.Parent==p.Id&&q.K==Kind.Борт&&q.Profile.Count>=3).Select(q=>q.Z+q.H-p.Z).DefaultIfEmpty(p.H).Min()
        :p.H;
    static bool Supported(Part p,Part b){
        if(b==null||p.Z>b.Z+b.H+2||p.Z+p.H<b.Z-2)return false;
        if(p.K==Kind.Крыша&&b.K==Kind.Борт&&b.Profile.Count==4){
            var top=Shape.Top(p);
            for(int i=0;i<2;i++){
                float x=b.Profile[i].X,y=-Math.Sign(b.Y)*(i==0?b.RearInset:b.FrontInset);
                if(Shape.Contains(top,b.Pos+Shape.Rotate(new(x+(i==0?1:-1),y),b.Angle)))return true;
            }
            return false;
        }
        return Shape.Overlap(Shape.Top(p),Shape.Top(b));

    }
    public static string[] Stats(Plan d){
        var ps=d.Parts;float m=ps.Sum(Mass),speed=Speed(d);
        int A(Kind k)=>ps.Where(p=>p.K==k||p.K==Kind.Днище).Sum(p=>p.Armor*(100+p.Slope)/10);
        var guns=ps.Where(p=>p.Gun);
        return [$"МАССА {m:F1}  СКОРОСТЬ {speed:F1}",$"МАНЕВР {speed*100/(m+10):F1}  ХОД {speed*(5+ps.Count(p=>p.K==Kind.Бак)):F0}",
            $"ЛОБ {A(Kind.Лоб)} БОРТ {A(Kind.Борт)} ТЫЛ {A(Kind.Корма)}",
            $"ОГОНЬ {guns.Sum(p=>p.Bore*p.L/40)} ТЕМП {guns.Sum(p=>900/p.Bore)}",
            $"ОБЗОР {20+10*ps.Count(p=>p.K is Kind.Прибор or Kind.Башенка)} ЭНЕРГИЯ {ps.Count+guns.Sum(p=>p.Bore/10)}",
            $"СВОБОДНО {ps.Where(p=>p.K is Kind.Днище or Kind.Башня or Kind.Рубка).Sum(p=>Volume(p)*CompartmentHeight(d,p)/p.H)-ps.Where(p=>p.Inside).Sum(Volume)-guns.Sum(p=>p.Width*p.H*p.Bore/10):F0}",
            Total(ps).ToString()];
    }
    public static IEnumerable<Issue> Check(Plan d){
        var ps=d.Parts;
        foreach(var k in new[]{Kind.Днище,Kind.Мотор,Kind.Ствол})
            if(!ps.Any(p=>p.K==k))yield return new(0,"НУЖЕН УЗЕЛ "+k.ToString().ToUpperInvariant());
        foreach(int s in new[]{-1,1})
            if(!ps.Any(p=>p.K==Kind.Лента&&p.Y*s>0))yield return new(0,s<0?"НЕТ ЛЕВОЙ ЛЕНТЫ":"НЕТ ПРАВОЙ ЛЕНТЫ");
        var ready=new HashSet<int>();
        while(ps.Where(p=>p.Dependencies().All(ready.Contains)).Count(p=>ready.Add(p.Id))>0){}
        foreach(var p in ps){
            if(!ready.Contains(p.Id))yield return new(p.Id,"НЕТ КРЕПЛЕНИЯ ИЛИ ЦИКЛ");
            var b=d.Find(p.Parent);
            if(p.K==Kind.Подвеска&&!ps.Any(h=>h.K==Kind.Днище&&Math.Abs(h.Y-p.Y)<=h.W/2+p.W/2+3&&Math.Abs(h.X-p.X)<(h.L+p.L)/2))
                yield return new(p.Id,"ПОДВЕСКА ВНЕ КОРПУСА");
            if(p.Wheel&&b?.K!=Kind.Подвеска)yield return new(p.Id,"НУЖНА ПОДВЕСКА");
            if(p.K is not (Kind.Днище or Kind.Подвеска) && !Supported(p,b))
                yield return new(p.Id,"НЕТ ОПОРЫ");
            if(p.Gun && b!=null){
                if(b.K is not (Kind.Маска or Kind.Башня or Kind.Днище or Kind.Рубка or Kind.Надстройка))yield return new(p.Id,"НЕ ПОДХОДИТ КРЕПЛЕНИЕ");
                if(p.Width+3>b.Width||p.Bore/12>b.H)yield return new(p.Id,"РАСШИРЬ ОПОРУ ИЛИ УМЕНЬШИ КАЛИБР");
            }
            if(p.Inside&&b!=null&&(p.Z+p.H>b.Z+CompartmentHeight(d,b)||Shape.Top(p).Any(v=>!Shape.Contains(Shape.Top(b),v))))yield return new(p.Id,"ВНЕ ОТСЕКА");
            if(p.K==Kind.Лента&&p.Classic<0&&p.Mounts.Count(i=>d.Find(i)?.Wheel==true)<2)yield return new(p.Id,"НУЖНЫ ДВА КОЛЕСА");
            foreach(var q in ps.Where(q=>q.Id<p.Id&&p.Layer==q.Layer&&q.Z<p.Z+p.H&&p.Z<q.Z+q.H))
                if(Shape.Overlap(Shape.Top(p),Shape.Top(q)))yield return new(p.Id,"ПЕРЕСЕЧЕНИЕ С "+q.Id);
            if(p.K==Kind.Люк&&ps.Any(q=>q.Z>=p.Z+p.H&&Shape.Contains(Shape.Top(q),p.Pos)))yield return new(p.Id,"ЛЮК ПЕРЕКРЫТ",false);
        }
        if(ps.Sum(Mass)>200)yield return new(0,"НИЗКАЯ ПОДВИЖНОСТЬ",false);
    }
}

