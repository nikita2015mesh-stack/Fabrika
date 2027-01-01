using Microsoft.Xna.Framework;
public partial class FactoryGame
{
    int transformMode,handle=-1;
    readonly Vector2[] tips=new Vector2[3];
    Vector2 pivot,dragAxis,ringCenter;
    readonly float[] signs=new float[3]; 
    float lastRadians,rotation;
    Field activeField;
    static readonly Color[] axisColors={new(255,94,88),new(81,231,141),new(83,166,255)};
    static readonly string[] dimensions={"ДЛИНА","ШИРИНА","ВЫСОТА"};
    static readonly string[] positions={"X","Y","ВЫСОТА ОСИ"};
    void Handles(){
        var p=Pick;
        clip=new(20,114,Right-20,438);
        float c=MathF.Cos(yaw),s=MathF.Sin(yaw),up=MathF.Sin(elevation);
        Vector2 Project(float x,float y,float z)=>new Vector2((x*c-y*s)*778/256,
            ((x*s+y*c)*up-z*MathF.Cos(elevation))*426/144)*(.45f*zoom);
        var center=new Vector2((Right+20)/2,321)+Project(p.X,p.Y,p.Z+p.H*.5f-22+(view==3?p.Layer*3:0));
        pivot=Vector2.Clamp(center,new(246,216),new(Right-108,420));
        if(center!=pivot)Line(pivot,Vector2.Clamp(center,new(20,114),new(Right,550)),Color.Gray);
        void Ring(Vector2 o,float r,Color color){
            Vector2 prev=o+new Vector2(r,0);
            for(int j=1;j<=64;j++){
                float a=j*MathHelper.TwoPi/64;
                var next=o+new Vector2(MathF.Cos(a),MathF.Sin(a))*r;
                Line(prev,next,color,4);prev=next;
            }
        }
        void Mark(Vector2 o,Vector2 dir,bool cube,Color color,int n){
            if(cube){Box((int)o.X-n,(int)o.Y-n,n*2,n*2,color);return;}
            var side=new Vector2(-dir.Y,dir.X);
            for(int j=0;j<n*2;j++){
                var v=o+dir*(n-j);
                Line(v-side*j*.5f,v+side*j*.5f,color);
            }
        }
        if(transformMode==1){
            Ring(pivot,85,handle==3?Gold:axisColors[2]);
            float a=yaw+MathHelper.ToRadians(p.Angle);
            var d=new Vector2(MathF.Cos(a),MathF.Sin(a));
            Mark(pivot+d*85,new(-d.Y,d.X),false,Color.White,11);
            Text(p.Angle.ToString(),(int)pivot.X,(int)pivot.Y,Color.White,16);
        }else{
            float a=transformMode==2?MathHelper.ToRadians(p.Angle):0;
            for(int i=0;i<3;i++){
                var v=i==2?Project(0,0,1):Project(MathF.Cos(a),MathF.Sin(a),0);
                a+=MathHelper.PiOver2;
                var dir=Vector2.Normalize(v);
                if(i<2&&Math.Abs(dir.X)<.45f)dir=Vector2.Normalize(new Vector2(dir.X<0?-.55f:.55f,dir.Y));
                signs[i]=i==1&&Vector2.Dot(dir,tips[0]-pivot)>74?-1:1;
                dir*=signs[i];
                tips[i]=pivot+dir*88;
                var color=handle==i?Gold:axisColors[i];
                Line(pivot,tips[i],Ink,6);Line(pivot,tips[i],color,4);
                Mark(tips[i],dir,transformMode==2,color,11);
                var label=pivot+dir*61;
                Box((int)label.X-10,(int)label.Y-12,21,25,Ink);
                Text("XYZ"[i].ToString(),(int)label.X,(int)label.Y,color,12);
            }
            Box((int)pivot.X-5,(int)pivot.Y-5,10,10,Color.White);
        }
        for(int i=0;i<3;i++){
            int k=i,y=180+i*80;
            Btn(30,y,104,"",()=>transformMode=k,transformMode==i,72);
            var col=transformMode==i?Ink:Color.White;
            var o=new Vector2(80,y+24);
            if(i==1){Ring(o,13,col);Mark(o+new Vector2(14,0),Vector2.UnitY,false,col,6);}
            else foreach(var dir in new[]{Vector2.UnitX,-Vector2.UnitX,-Vector2.UnitY}){
                Line(o,o+dir*16,col,3);Mark(o+dir*16,dir,i==2,col,5);
            }
            Text(i==0?"СДВИГ":i==1?"ПОВОРОТ":"РАЗМЕР",81,y+55,col,11);
        }
        if(handle>=0)Text(activeField.Name+" "+Fields(p).First(f=>f.Name==activeField.Name).Value,(Right+20)/2,140,Gold,15);
    }
    bool BeginHandle(Vector2 pos){
        if(Pick==null)return false;
        start=pos;
        if(transformMode==1){
            if(Math.Abs(Vector2.Distance(pos,pivot)-85)>26)return false;
            handle=3;ringCenter=pivot;rotation=0;
            lastRadians=MathF.Atan2(pos.Y-pivot.Y,pos.X-pivot.X);
        }else{
            int i=Enumerable.Range(0,3).MinBy(j=>Vector2.DistanceSquared(pos,tips[j]));
            if(Vector2.Distance(pos,tips[i])>36)return false;
            handle=i;dragAxis=Vector2.Normalize(tips[i]-pivot)*(transformMode==0?signs[i]:1);
        }
        string name=transformMode==1?"УГОЛ":(transformMode==0?positions:dimensions)[handle];
        activeField=Fields(Pick).First(f=>f.Name==name);
        return true;
    }
    void DragHandle(Vector2 pos){
        if(Pick==null||screen!=3){handle=-1;return;}
        var f=activeField;
        int n;
        if(handle==3){
            float a=MathF.Atan2(pos.Y-ringCenter.Y,pos.X-ringCenter.X);
            rotation+=MathHelper.WrapAngle(a-lastRadians);lastRadians=a;
            n=f.Value+(int)MathF.Round(MathHelper.ToDegrees(rotation));
            while(n>180)n-=360;
            while(n< -180)n+=360;
        }else n=Math.Clamp(f.Value+Grid(Vector2.Dot(pos-start,dragAxis)/(zoom*1.35f)),f.Min,f.Max);
        if(Fields(Pick).First(x=>x.Name==f.Name).Value==n)return;
        Change((d,q)=>{
            f.Set(q,n);
            if(group&&q.Group!=0&&transformMode==2)
                foreach(var other in d.Parts.Where(o=>o!=q&&o.Group==q.Group))f.Set(other,n);
        });
    }
}

