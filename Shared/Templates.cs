using Microsoft.Xna.Framework;
public partial class FactoryGame
{
    static readonly List<(string name,Vector2[] path)> templates=MakeTemplates();
    bool palette;
    int stencil=-1;
    Vector2 anchor;
    static List<(string,Vector2[])> MakeTemplates(){
        var list=new List<(string,Vector2[])>();
        void Add(string name,params Vector2[] path){
            var lo=path.Aggregate(Vector2.Min);var hi=path.Aggregate(Vector2.Max);
            list.Add((name,path.Select(v=>(v-lo)/(hi-lo)).ToArray()));
        }
        Vector2[] Radial(int n,Func<int,float> radius)=>Enumerable.Range(0,n).Select(i=>{
            float a=MathHelper.TwoPi*i/n-MathHelper.PiOver2;
            return new Vector2(MathF.Cos(a),MathF.Sin(a))*radius(i);
        }).ToArray();
        void Polygon(string name,int n)=>Add(name,Radial(n,i=>1));
        void Rounded(string name,float r,bool tail){
            var path=new List<Vector2>();
            for(int i=0;i<4;i++){
                var center=new Vector2(i<2?1-r:r,i==1||i==2?1-r:r);
                for(int j=0;j<=5;j++){
                    float a=(i-1+j/5f)*MathHelper.PiOver2;
                    path.Add(center+new Vector2(MathF.Cos(a),MathF.Sin(a))*r);
                }
                if(tail&&i==1)path.AddRange(new Vector2[]{new(.52f,1),new(.22f,1.35f),new(.31f,1)});
            }
            Add(name,path.ToArray());
        }
        Add("ПРЯМОУГОЛЬНИК",new(0,0),new(1,0),new(1,1),new(0,1));
        Rounded("СКРУГЛЕНИЕ",.2f,false);
        Polygon("ОВАЛ",40);
        Polygon("ТРЕУГОЛЬНИК",3);
        Add("ПРЯМОЙ УГОЛ",new(0,0),new(1,1),new(0,1));
        Polygon("РОМБ",4);Polygon("ПЯТИУГОЛЬНИК",5);Polygon("ШЕСТИУГОЛЬНИК",6);
        Add("ТРАПЕЦИЯ",new(2,0),new(8,0),new(10,6),new(0,6));
        Add("МОЛНИЯ",new(4,0),new(1,0),new(0,6),new(2,6),new(1,10),new(6,4),new(3,4));
        Vector2[] arrow={new(0,3),new(5,3),new(5,0),new(10,5),new(5,10),new(5,7),new(0,7)};
        foreach(var name in new[]{"ВПРАВО","ВНИЗ","ВЛЕВО","ВВЕРХ"}){
            Add(name,arrow);arrow=arrow.Select(v=>new Vector2(-v.Y,v.X)).ToArray();
        }
        foreach(int n in new[]{4,5,6})Add("ЗВЕЗДА "+n,Radial(n*2,i=>i%2==0?1:n==4?.32f:.48f));
        Rounded("ВЫНОСКА",.08f,true);Rounded("ДИАЛОГ",.29f,true);
        var bubble=Radial(32,i=>1).ToList();
        bubble.Insert(19,new(-.85f,1.55f));Add("РЕЧЬ",bubble.ToArray());
        Add("СЕРДЦЕ",Enumerable.Range(0,40).Select(i=>{
            float a=i*MathHelper.TwoPi/40,s=MathF.Sin(a);
            return new Vector2(16*s*s*s,-13*MathF.Cos(a)+5*MathF.Cos(2*a)+2*MathF.Cos(3*a)+MathF.Cos(4*a));
        }).ToArray());
        Add("ОБЛАКО",Radial(48,i=>1+.09f*MathF.Cos(i*MathHelper.TwoPi/6)));
        Add("ЛИНИЯ",new(0,1),new(.45f,0),new(1,.75f));
        var wave=Enumerable.Range(0,21).Select(i=>new Vector2(i,MathF.Sin(i*MathF.PI/10))).ToArray();
        Add("ВОЛНА",wave.Concat(wave.Reverse().Select(v=>v+new Vector2(0,.32f))).ToArray());
        return list;
    }
    void DrawTemplates(){
        clip=new(28,130,1064,464);
        for(int i=0;i<templates.Count;i++){
            int k=i,x=32+i%6*176,y=133+i/6*115;
            var (name,path)=templates[k];
            Btn(x,y,174,"",()=>{stencil=k;palette=false;stroke.Clear();sketchHint="";},k==stencil,109);
            var col=k==stencil?Ink:Mint;
            Vector2 Point(int j)=>new Vector2(x+52,y+10)+path[j%path.Length]*new Vector2(64,58);
            for(int j=0;j<path.Length;j++){
                if(name!="ЛИНИЯ"||j+1<path.Length)Line(Point(j),Point(j+1),col,3);
                if(name=="ЛИНИЯ")Dot((int)Point(j).X-4,(int)Point(j).Y-4,10,10,col);
            }
            Text(name,x+85,y+88,col,11);
        }
        Text("ВЫБЕРИ ФИГУРУ",560,628,Mint,16);
        Btn(30,665,400,"НАЗАД",()=>palette=false);
        Btn(691,665,400,"ОТ РУКИ",()=>{palette=false;stencil=-1;stroke.Clear();sketchHint="";});
    }
    void Stamp(Vector2 end){
        var lo=Vector2.Min(anchor,end);var size=Vector2.Max(anchor,end)-lo;
        if(size.Length()<22){
            size=new(280,280);
            lo=Vector2.Clamp(anchor-size/2,new(44,150),new Vector2(1076,574)-size);
        }
        stroke.Clear();
        foreach(var v in templates[stencil].path)stroke.Add(lo+v*size);
        stroke.Add(stroke[0]);
    }
}
