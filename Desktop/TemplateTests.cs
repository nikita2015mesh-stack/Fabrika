using Microsoft.Xna.Framework;
public partial class FactoryGame
{
    public static void CheckTemplates(){
        if(templates.Count!=24)throw new Exception("Template count");
        foreach(var (name,path) in templates){
            if(name=="ЛИНИЯ"){
                var points=new List<Vector2>();
                bool Tap(float x,float y)=>PlaceVertex(points,new(x,y),out _);
                if(Tap(50,50)||Tap(200,50)||Tap(50,50)||Tap(200,200)||Tap(50,200)
                    ||points.Count!=4||!Tap(55,55)||points.Count!=4)
                    throw new Exception("Polyline closure");
                continue;
            }
            var v=path.Select(x=>x*280).ToArray();
            float area=0;
            for(int i=0;i<v.Length;i++)area+=Shape.Cross(v[i],v[(i+1)%v.Length]);
            if(!float.IsFinite(area)||Math.Abs(area)<2500||Shape.Bad(v).Item1>=0)
                throw new Exception("Invalid contour "+name);
        }
        Console.WriteLine("23 contours and polyline OK");
    }
}
