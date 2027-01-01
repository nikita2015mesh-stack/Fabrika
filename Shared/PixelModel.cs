using Microsoft.Xna.Framework;
using Microsoft.Xna.Framework.Graphics;

public partial class FactoryGame
{
    bool solid=true, orbit;
    float yaw=.56f, elevation=.46f;
    Vector2 turnStart;
    readonly PixelModel model=new(), rival=new();

    sealed class PixelModel
    {
        public static void Bake(Part p,bool battle,bool enemy,int highlight,Action<float,float,float,float,Color> emit){
        var shape=Shape.Local(p);
        float l=shape.Min(a=>a.X),b=shape.Max(a=>a.X),w=shape.Min(a=>a.Y),e=shape.Max(a=>a.Y);
        float step=Math.Max(battle?3:2,Math.Max(b-l,e-w)/72);
        var paint=enemy&&p.Paint.Color==0?new Color(196,77,52):colors[p.Paint.Color];
        if(p.K==Kind.Фара)paint=Color.LightYellow;
        if(p.Id==highlight)paint=Color.Lerp(paint,Gold,.78f);
        var sideShape=p.Profile.ToArray();
        float ca=MathF.Cos(MathHelper.ToRadians(p.Angle)),sa=MathF.Sin(MathHelper.ToRadians(p.Angle));
        for(float x=l+Math.Min(step,b-l)/2;x<b;x+=step)
        for(float y=w+Math.Min(step,e-w)/2;y<e;y+=step){
            if(!Shape.Contains(shape,new(x,y)))continue;
            for(float z=Math.Min(step,p.H)/2;z<p.H;z+=step){
                bool top=z+step>=p.H;
                if(!battle&&!top&&z>=step&&p.Points.Count==0&&p.K is Kind.Днище or Kind.Башня or Kind.Борт or Kind.Крыша&&
                    x>l+step+3&&x<b-step-3&&y>w+step+3&&y<e-step-3)continue;
                float dx=x,dy=y;
                Color col=paint;
                if(p.K==Kind.Лента||p.Wheel){
                    float h=p.H*.5f;
                    float ax=p.Wheel?x:Math.Max(0,Math.Abs(x)-p.L*.5f+h);
                    if(sideShape.Length>=3?!Shape.Contains(sideShape,new(x,h-z)):ax*ax+(z-h)*(z-h)>h*h)continue;
                    float spoke=p.Wheel?x:(x-l)%14-7;
                    float radius=spoke*spoke+(z-h)*(z-h);
                    col=radius<6?Color.LightSteelBlue:radius<25?paint:radius<36?Ink:
                        ((int)((x-l)/step)%2==0?new Color(47,59,68):new Color(75,90,98));
                }else{
                    if(p.K is Kind.Борт or Kind.Лоб or Kind.Корма){
                        if(sideShape.Length>=3&&!Shape.Contains(sideShape,new(x,p.H*.5f-z)))continue;
                        float t=z/p.H;
                        if(p.K==Kind.Борт){
                            float left=l,right=b;
                            if(sideShape.Length==4){
                                left=MathHelper.Lerp(l,sideShape[0].X,t);
                                right=MathHelper.Lerp(b,sideShape[1].X,t);
                            }
                            float inset=MathHelper.Lerp(p.RearInset,p.FrontInset,(x-left)/Math.Max(1,right-left));
                            dy-=Math.Sign(p.Y)*inset*t;
                        }else{
                            dx+=(p.RearInset-p.FrontInset)*t;
                            dy*=1-2*p.TopInset*t/p.Width;
                        }
                    }
                    float taper=1-2*p.Slope*.01f*z/p.H;
                    dx*=taper;
                    if(p.K==Kind.Башня&&p.Points.Count==0){dx*=1-.14f*z/p.H;dy*=1-.18f*z/p.H;}
                    if(p.Gun&&(x>b-5||x<l+10))col=Color.Lerp(col,Ink,.42f);
                    if(p.K==Kind.Эмблема)col=Color.Ivory;
                    if(p.Paint.Pattern>0&&MathF.Sin(x/p.Paint.Scale)+MathF.Cos(y/p.Paint.Scale+z*.2f)>.45f)col=Color.Lerp(col,Ink,.35f);
                }
                if(!top)col=Color.Lerp(col,Ink,.24f+.18f*(1-z/p.H));
                else if(x<l+step||y<w+step)col=Color.Lerp(col,Color.Ivory,.24f);
                emit(p.X+dx*ca-dy*sa,p.Y+dx*sa+dy*ca,p.Z+z,step,col);
            }
        }
        }
        const int W=256,H=144;
        readonly Color[] pixels=new Color[W*H];
        readonly float[] depth=new float[W*H];
        readonly int[] ids=new int[W*H];
        Texture2D texture;
        Rectangle bounds;
        object key;
        public int Hit(Vector2 v){
            if(!bounds.Contains(v.ToPoint()))return 0;
            return ids[(int)((v.Y-bounds.Y)*H/bounds.Height)*W+(int)((v.X-bounds.X)*W/bounds.Width)];
        }
        public void Show(FactoryGame game,Plan plan,Rectangle rect,float angle,float pitch,float scale,int highlight=0,int mode=0,bool build=false,bool enemy=false,float main=0,float aux=0,DamageModel damage=null){
            bounds=rect;
            texture??=new Texture2D(game.GraphicsDevice,W,H);
            var state=(plan,angle,pitch,scale,highlight,mode,build,plan.Paid.Count,enemy,main,aux,damage,damage?.Count);
            if(!state.Equals(key)){
                key=state;
                Array.Clear(pixels);Array.Clear(ids);Array.Fill(depth,float.MinValue);
                float c=MathF.Cos(angle),s=MathF.Sin(angle),up=MathF.Sin(pitch),flat=MathF.Cos(pitch);
                void Cube(float x,float y,float z,float step,Color tint,int id){
                    float forward=x*s+y*c;
                    int u=(int)(128+(x*c-y*s)*scale),v=(int)(72+(forward*up-(z-22)*flat)*scale);
                    float d=forward*flat+z*up;
                    int r=Math.Max(1,(int)MathF.Ceiling(step*scale*.72f));
                    for(int j=Math.Max(0,v-r);j<Math.Min(H,v+r);j++)
                    for(int i=Math.Max(0,u-r);i<Math.Min(W,u+r);i++){
                        int n=j*W+i;
                        if(depth[n]>d)continue;
                        depth[n]=d;ids[n]=id;
                        pixels[n]=game.screen==15?tint:j<v-r/2?Color.Lerp(tint,Color.White,.09f):i<u?Color.Lerp(tint,Ink,.09f):tint;
                    }
                }
                var primary=plan.Parts.Where(t=>t.K==Kind.Башня).MaxBy(t=>t.X);
                foreach(var p in plan.Parts){
                    var root=p;
                    if(main!=0||aux!=0)for(int j=0;j<12&&root.K!=Kind.Башня&&plan.Find(root.Parent) is Part parent;j++)root=parent;
                    float a=root.K==Kind.Башня?(root==primary?main:aux-(plan.Parts.Any(g=>g.Gun&&g.Parent==root.Id&&g.Angle==180)?MathF.PI:0)):0;
                    float cr=MathF.Cos(a),sr=MathF.Sin(a);
                    if(build&&!plan.Paid.ContainsKey(p.Id)&&p.Id!=highlight)continue;
                    if(mode==1&&!p.Inside&&p.K!=Kind.Днище&&p.Id!=highlight)continue;
                    if(mode==2&&p.Id!=highlight&&p.Parent!=highlight&&plan.Find(highlight)?.Parent!=p.Id)continue;

                    void Project(float x,float y,float z,float step,Color col){
                        float xx=x-root.X,yy=y-root.Y;
                        Cube(root.X+xx*cr-yy*sr,root.Y+xx*sr+yy*cr,z+(mode==3?p.Layer*3:0),step,col,p.Id);
                    }
                    if(damage!=null){
                        foreach(var cell in damage.Cells[p.Id]){
                            if(cell.Hidden)continue;
                            var col=cell.Color;
                            if(enemy&&p.Paint.Color==0&&!cell.Burnt)col=new Color(col.G*1.35f/255f,col.G*.54f/255f,col.B*.72f/255f);
                            if(a==0)Cube(cell.P.X,cell.P.Y,cell.P.Z,cell.Step,col,p.Id);
                            else Project(cell.P.X,cell.P.Y,cell.P.Z,cell.Step,col);
                        }
                    }else Bake(p,false,enemy,highlight,Project);
                }
                texture.SetData(pixels);
            }
            game.batch.Draw(texture,rect,Color.White);
        }
    }
    void Studio(){
        int width=Right-20;
        Box(20,114,width,438,new Color(24,38,48));
        for(int i=0;i<width;i+=32)for(int j=0;j<430;j+=32)Box(22+i,118+j,3,3,new Color(54,75,84));
        int mid=20+width/2;
        for(int i=-16;i<=16;i++){
            int r=(int)(width*.39f*MathF.Sqrt(1-i*i/270f));
            Box(mid-r,394+i*5,2*r,5,new Color(13,25,33));
        }
        int size=Math.Min(width,778);
        model.Show(this,Doc,new(mid-size/2,108,size,426),yaw,elevation,zoom*.45f,selected,view,screen==4);
        Text(Doc.Parts.Count==0?"НАЧНИ С КОРПУСА / ДНИЩЕ":"ВЕДИ ПО ФОНУ ДЛЯ ПОВОРОТА",mid,540,Mint,13);
    }
}





