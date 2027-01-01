using Microsoft.Xna.Framework;
using System.Runtime.CompilerServices;

public static class Shape
{
    // Plans are replaced on commit. Mutable previews have their own cache keys.
    static readonly ConditionalWeakTable<Part,Vector2[]> cache=new();
    public static Vector2 Rotate(Vector2 v,float angle){
        float a=MathHelper.ToRadians(angle);
        return new(v.X*MathF.Cos(a)-v.Y*MathF.Sin(a),v.X*MathF.Sin(a)+v.Y*MathF.Cos(a));
    }
    public static Vector2[] Local(Part p){
        if(p.Points.Count>=3)return p.Points.ToArray();
        float l=p.L/2f,w=p.Width/2,c=Math.Min(3,Math.Min(l,w)*.45f);
        if(p.Gun){
            float tip=w*(1-.15f*p.Style);
            return [new(-l,-w),new(l,-tip),new(l,tip),new(-l,w)];
        }
        if(p.K is Kind.Погон or Kind.Люк or Kind.Башенка)
            return Circle(l,w);
        return [new(-l+c,-w),new(l-c,-w),new(l,-w+c),new(l,w-c),new(l-c,w),new(-l+c,w),new(-l,w-c),new(-l,-w+c)];
    }
    static Vector2[] Circle(float x,float y)=>Enumerable.Range(0,20).Select(i=>new Vector2(x*MathF.Cos(i*MathF.PI/10),y*MathF.Sin(i*MathF.PI/10))).ToArray();
    public static Vector2[] Top(Part p)=>cache.GetValue(p,q=>Local(q).Select(v=>q.Pos+Rotate(v,q.Angle)).ToArray());
    public static Vector2[] Side(Part p){
        float z=-p.Z,h=p.H;
        if(p.Profile.Count>=3)return p.Profile.Select(v=>v+new Vector2(p.X,z-h/2)).ToArray();
        if(p.Wheel)return Circle(p.L/2f,h/2).Select(v=>v+new Vector2(p.X,z-h/2)).ToArray();
        float a=Top(p).Min(v=>v.X),b=Top(p).Max(v=>v.X),s=(b-a)*p.Slope/100;
        return [new(a,z),new(a+s,z-h),new(b-s,z-h),new(b,z)];
    }
    public static float Cross(Vector2 a,Vector2 b)=>a.X*b.Y-a.Y*b.X;
    public static float Area(Part p){
        var v=Top(p);float a=0;
        for(int i=0;i<v.Length;i++)a+=Cross(v[i],v[(i+1)%v.Length]);
        return Math.Abs(a)/2;
    }
    public static bool Contains(Vector2[] v,Vector2 p){
        bool inside=false;
        for(int i=0,j=v.Length-1;i<v.Length;j=i++){
            var a=v[i];var b=v[j];
            if((a.Y>p.Y)!=(b.Y>p.Y)&&p.X<(b.X-a.X)*(p.Y-a.Y)/(b.Y-a.Y)+a.X)inside=!inside;
        }
        return inside;
    }
    static bool Cut(Vector2 a,Vector2 b,Vector2 c,Vector2 d,bool touch){
        float x=Cross(b-a,c-a)*Cross(b-a,d-a),y=Cross(d-c,a-c)*Cross(d-c,b-c);
        if(!touch)return x<0&&y<0;
        return x<=0&&y<=0&&Math.Max(a.X,b.X)>=Math.Min(c.X,d.X)&&Math.Max(c.X,d.X)>=Math.Min(a.X,b.X)
            &&Math.Max(a.Y,b.Y)>=Math.Min(c.Y,d.Y)&&Math.Max(c.Y,d.Y)>=Math.Min(a.Y,b.Y);
    }
    public static (int,int) Bad(Vector2[] v){
        int n=v.Length;
        for(int i=0;i<n;i++)for(int j=i+2;j<n;j++)
            if((j+1)%n!=i&&Cut(v[i],v[(i+1)%n],v[j],v[(j+1)%n],true))return(i,j);
        return(-1,-1);
    }
    public static bool Overlap(Vector2[] a,Vector2[] b){
        if(a.Any(v=>Contains(b,v))||b.Any(v=>Contains(a,v)))return true;
        for(int i=0;i<a.Length;i++)for(int j=0;j<b.Length;j++)
            if(Cut(a[i],a[(i+1)%a.Length],b[j],b[(j+1)%b.Length],false))return true;
        return false;
    }
    public static bool Blocked(Plan d,Part t,int angle){
        var v=Top(t).Select(x=>t.Pos+Rotate(x-t.Pos,angle)).ToArray();
        return d.Parts.Any(q=>q!=t&&q.Parent!=t.Id&&q.K is Kind.Башня or Kind.Рубка or Kind.Надстройка
            &&q.Z<t.Z+t.H&&t.Z<q.Z+q.H&&Overlap(v,Top(q)));
    }
}

