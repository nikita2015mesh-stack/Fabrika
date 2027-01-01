using Microsoft.Xna.Framework;
public partial class FactoryGame
{
    static readonly Color[] colors={new(113,145,72),new(187,151,94),new(86,107,122),new(224,167,61),new(162,68,49),new(45,99,94),new(207,219,206),new(54,58,68)};
    int Right=>screen==3&&!panel?1100:804;
    float ScaleFor(bool side)=>side?zoom*.79f:zoom;
    Vector2 Center(bool side)=>new Vector2(Right/2+10,side?536:251)+new Vector2(side?pan.X*.79f:pan.X,side?0:pan.Y);
    Vector2 Offset(Part p,bool side)=>view==3?new(0,(side?-1:1)*p.Layer*3):Vector2.Zero;
    IEnumerable<Part> VisibleParts()=>Doc.Parts.Where(p=>view switch{
        1=>p.Inside||p.K==Kind.Днище||p.Id==selected,
        2=>p.Id==selected||p.Parent==selected||Pick?.Parent==p.Id,
        _=>true}).OrderBy(p=>p.Z+p.H).ThenBy(p=>p.Layer);
    Rectangle clip;
    void Dot(int x,int y,int w,int h,Color c){
        var r=Rectangle.Intersect(new(x,y,w,h),clip);
        if(r.Width>0&&r.Height>0)Box(r.X,r.Y,r.Width,r.Height,c);
    }
    void Line(Vector2 a,Vector2 b,Color c,int size=2){
        int steps=Math.Max(1,(int)Math.Max(Math.Abs(a.X-b.X),Math.Abs(a.Y-b.Y)));
        for(int i=0;i<=steps;i++){
            var v=Vector2.Lerp(a,b,(float)i/steps);
            Dot((int)v.X,(int)v.Y,size,size,c);
        }
    }
    void Polygon(Vector2[] v,Color fill,Color border,Paint paint=null,bool outline=false){
        if(!outline){
            var xs=new float[v.Length];
            int end=Math.Min(clip.Bottom,(int)v.Max(t=>t.Y));
            for(int y=Math.Max(clip.Top,(int)v.Min(t=>t.Y));y<=end;y++){
                int n=0;
                for(int i=0,j=v.Length-1;i<v.Length;j=i++){
                    var a=v[i];var b=v[j];
                    if((a.Y>y)!=(b.Y>y))xs[n++]=a.X+(y-a.Y)*(b.X-a.X)/(b.Y-a.Y);
                }
                Array.Sort(xs,0,n);
                for(int i=1;i<n;i+=2){
                    int x=(int)xs[i-1],w=(int)xs[i]-x;
                    Dot(x,y,w,1,fill);
                    if(paint==null)continue;
                    if(paint.Pattern>0){
                        int s=paint.Scale*3;
                        int shift=(int)(y*MathF.Sin(MathHelper.ToRadians(paint.Angle))+s*MathF.Sin(y*.04f*paint.Pattern));
                        for(int k=x+Math.Abs(shift%s);k<x+w;k+=s)
                            Dot(k,y,Math.Min(x+w-k,s/3),1,Color.Lerp(fill,Ink,.36f));
                    }
                    if(paint.Wear>0&&y%11<paint.Wear)Dot(x,y,Math.Min(w,paint.Wear),1,Color.SaddleBrown);
                }
            }
        }
        for(int i=0;i<v.Length;i++)Line(v[i],v[(i+1)%v.Length],border);
    }
    void Detail(Part p,Vector2[] v,bool side,Color color,float scale){
        if(p.K==Kind.Лента||p.Points.Count>0)return;
        var light=Color.Lerp(color,Color.Ivory,.48f);
        var dark=Color.Lerp(color,Ink,.56f);
        var center=v.Aggregate(Vector2.Zero,(a,b)=>a+b)/v.Length;
        if(side&&p.Wheel){
            Polygon(v.Select(a=>Vector2.Lerp(a,center,.26f)).ToArray(),color,light);
            for(int i=0;i<20;i+=5)Line(center,Vector2.Lerp(v[i],center,.4f),dark);
            return;
        }
        if(p.Gun&&v.Length==4){
            Vector2 A(float t)=>Vector2.Lerp(v[0],v[1],t);
            Vector2 B(float t)=>Vector2.Lerp(v[3],v[2],t);
            Line(Vector2.Lerp(A(0),B(0),.25f),Vector2.Lerp(A(1),B(1),.25f),light);
            foreach(float t in new[]{.22f,.28f,.86f,.97f})Line(A(t),B(t),dark,3);
            return;
        }
        if(p.L*scale<24||p.W*scale<16)return;
        var inner=v.Select(a=>Vector2.Lerp(a,center,.13f)).ToArray();
        Polygon(inner,color,dark,null,true);
        Line(inner[0],inner[1],light);
        foreach(var a in inner){
            Dot((int)a.X-2,(int)a.Y-2,5,5,dark);
            Dot((int)a.X-1,(int)a.Y-1,3,3,light);
        }
        if(!side&&v.Length==8&&p.K is Kind.Днище or Kind.Мотор or Kind.Радиатор or Kind.Решетка){
            for(float t=.08f;t<(p.K==Kind.Днище?.28f:.93f);t+=.05f){
                var a=Vector2.Lerp(inner[0],inner[1],t);
                var b=Vector2.Lerp(inner[5],inner[4],t);
                Line(Vector2.Lerp(a,b,.12f),Vector2.Lerp(a,b,.88f),dark,3);
            }
        }
    }
    void Preview(Plan d,int x,int y){
        clip=new(x-160,y-62,320,124);
        float s=62/Math.Max(50,d.Parts.SelectMany(Shape.Top).Select(v=>Math.Max(Math.Abs(v.Y),Math.Abs(v.X)*.42f)).DefaultIfEmpty().Max());
        foreach(var p in d.Parts.OrderBy(p=>p.Z))
            Polygon(Shape.Top(p).Select(v=>v*s+new Vector2(x,y)).ToArray(),colors[p.Paint.Color],Ink);
    }
    void DrawPlan(){
        bool test=screen==6;
        
        var errors=Balance.Check(Doc).Where(i=>i.Critical).Select(i=>i.Id).ToHashSet();
        foreach(bool side in new[]{false,true}){
            float zoom=ScaleFor(side);
            clip=side?new(20,397,Right-20,155):new(20,115,Right-20,276);
            var center=Center(side);
            int step=(int)(zoom*8);
            for(int x=(int)center.X%step;x<Right;x+=step)Dot(x,clip.Y,1,clip.Height,Panel);
            for(int y=clip.Y+(int)(center.Y-clip.Y)%step;y<clip.Bottom;y+=step)Dot(20,y,Right,1,Panel);
            float Road(float x)=>test?2*MathF.Sin((x+run)*.18f):0;
            if(side)for(int x=20;x<Right;x++)Dot(x,(int)(center.Y+zoom*Road((x-center.X)/zoom)),1,3,Mint);
            foreach(var p in VisibleParts()){
                bool pick=selected==p.Id&&screen<=4;
                bool ghost=screen==4&&!Doc.Paid.ContainsKey(p.Id);
                var offset=center+Offset(p,side)*zoom;
                if(screen==4&&p.Id==fitted)offset.Y-=assembly*140;
                if(side&&p.Wheel)offset.Y+=Road(p.X)*zoom;
                var tower=p;
                if(test)for(int j=0;j<Doc.Parts.Count&&tower!=null&&tower.K!=Kind.Башня;j++)tower=Doc.Find(tower.Parent);
                Vector2 Project(Vector2 v){
                    if(test&&!side&&tower!=null)v=tower.Pos+Shape.Rotate(v-tower.Pos,tower.Sector*.5f*MathF.Sin(run*.04f));
                    return offset+zoom*v;
                }
                var v=(side?Shape.Side(p):Shape.Top(p)).Select(Project).ToArray();
                var color=colors[p.Paint.Color];
                if(p.K==Kind.Башня)color=Color.Lerp(color,Color.YellowGreen,.3f);
                if(p.Gun)color=Color.Lerp(color,Ink,.36f);
                if(side)color=Color.Lerp(color,Ink,.25f);
                if(Draft!=null&&pick)color=new Color(color,145);
                var border=ghost?Color.DarkSlateGray:Color.Lerp(color,Color.White,.42f);
                if(side&&p.K==Kind.Лента&&p.Mounts.Count>1){
                    var wheels=p.Mounts.Select(Doc.Find).Where(q=>q!=null).OrderBy(q=>q.X).ToArray();
                    if(wheels.Length>=2)v=wheels.Select(q=>Project(new(q.X,Road(q.X)-q.Z-q.H))).Concat(wheels.Reverse().Select(q=>Project(new(q.X,Road(q.X)-q.Z)))).ToArray();
                }
                Polygon(v,color,border,p.Paint,ghost||side&&p.K==Kind.Лента);
                if(ghost)continue;
                Detail(p,v,side,color,zoom);
                if(!side&&p.K==Kind.Лента){
                    for(int i=1;i<p.L;i+=4+p.Style){
                        Vector2 Point(float y)=>Project(p.Pos+Shape.Rotate(new(i-p.L/2,y),p.Angle));
                        Line(Point(-p.W*.42f),Point(p.W*.42f),Ink);
                    }
                }
                if(side&&p.Wheel||!side&&p.K is Kind.Болт or Kind.Люк or Kind.Эмблема){
                    var a=Project(side?new(p.X,-p.Z-p.H/2):p.Pos);
                    Dot((int)a.X-4,(int)a.Y-4,9,9,Ink);Dot((int)a.X-2,(int)a.Y-2,5,5,Gold);
                }
                if(!side&&p.K==Kind.Номер&&clip.Contains(Project(p.Pos).ToPoint()))Text(p.Number.ToString(),(int)Project(p.Pos).X,(int)Project(p.Pos).Y,Color.White,10);
            }
            if(Pick!=null&&screen<=4){
                var p=Pick;var offset=center+Offset(p,side)*zoom;
                var v=(side?Shape.Side(p):Shape.Top(p)).Select(t=>offset+t*zoom).ToArray();
                Polygon(v,Ink,errors.Contains(p.Id)&&screen==3?Color.Salmon:Gold,null,true);
                if(!side){
                    var bad=Shape.Bad(v);
                    foreach(int i in new[]{bad.Item1,bad.Item2})if(i>=0)Line(v[i],v[(i+1)%v.Length],Color.Red,5);
                    if(p.Points.Count>0){
                        var pts=p.Points.Select(t=>offset+zoom*(p.Pos+Shape.Rotate(t,p.Angle))).ToArray();
                        for(int i=0;i<pts.Length;i++)Dot((int)pts[i].X-4,(int)pts[i].Y-4,9,9,i==vertex?Gold:Mint);
                    }
                    if(p.K==Kind.Башня)for(int a=-p.Sector/2;a<=p.Sector/2;a+=5){
                        var t=offset+zoom*(p.Pos+Shape.Rotate(new(p.L*.7f,0),a));
                        Dot((int)t.X,(int)t.Y,5,5,Shape.Blocked(Doc,p,a)?Color.Red:Mint);
                    }
                }
            }
            Text(side?"СБОКУ":"СВЕРХУ",74,clip.Top+15,Mint,12);
        }
    }
}
